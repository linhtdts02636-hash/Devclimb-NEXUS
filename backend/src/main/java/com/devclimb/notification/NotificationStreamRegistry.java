package com.devclimb.notification;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// Giữ các kết nối SSE đang mở theo từng người dùng, trong bộ nhớ của một instance backend duy nhất.
@Component
public class NotificationStreamRegistry {

	private static final Logger LOGGER = LoggerFactory.getLogger(NotificationStreamRegistry.class);
	// Token Firebase hết hạn sau một giờ và máy chủ không kiểm tra lại token, nên kết nối tự kết thúc sau 55 phút;
	// trình duyệt nối lại bằng token mới. Mỗi người tối đa 5 kết nối (nhiều tab), kết nối cũ nhất bị đóng trước.
	private static final long CONNECTION_TIMEOUT_MILLISECONDS = 55L * 60 * 1000;
	private static final int MAXIMUM_CONNECTIONS_PER_USER = 5;

	private final Map<Integer, List<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

	public SseEmitter register(Integer userId) {
		SseEmitter emitter = new SseEmitter(CONNECTION_TIMEOUT_MILLISECONDS);
		List<SseEmitter> emitters = emittersByUser.computeIfAbsent(userId, key -> new CopyOnWriteArrayList<>());
		while (emitters.size() >= MAXIMUM_CONNECTIONS_PER_USER) {
			SseEmitter oldest = emitters.remove(0);
			oldest.complete();
		}
		emitters.add(emitter);
		Runnable remove = () -> emitters.remove(emitter);
		emitter.onCompletion(remove);
		emitter.onTimeout(remove);
		emitter.onError(error -> remove.run());
		try {
			emitter.send(SseEmitter.event().name("ready").data("ok"));
		} catch (IOException exception) {
			remove.run();
		}
		return emitter;
	}

	public void push(Integer userId, NotificationDTO notification) {
		List<SseEmitter> emitters = emittersByUser.get(userId);
		if (emitters == null) {
			return;
		}
		for (SseEmitter emitter : emitters) {
			try {
				emitter.send(SseEmitter.event().name("notification").data(notification));
			} catch (IOException | IllegalStateException exception) {
				emitters.remove(emitter);
			}
		}
	}

	// Đóng mọi kết nối của một người, dùng khi tài khoản bị khoá giữa chừng.
	public void closeAll(Integer userId) {
		List<SseEmitter> emitters = emittersByUser.remove(userId);
		if (emitters != null) {
			emitters.forEach(SseEmitter::complete);
		}
	}

	// Dòng chú thích định kỳ giữ kết nối khỏi bị proxy cắt vì im lặng, và dọn kết nối đã chết.
	@Scheduled(fixedDelay = 25_000)
	void sendHeartbeat() {
		emittersByUser.forEach((userId, emitters) -> {
			for (SseEmitter emitter : emitters) {
				try {
					emitter.send(SseEmitter.event().comment("heartbeat"));
				} catch (IOException | IllegalStateException exception) {
					emitters.remove(emitter);
				}
			}
		});
		LOGGER.trace("Notification heartbeat sent to {} users", emittersByUser.size());
	}
}
