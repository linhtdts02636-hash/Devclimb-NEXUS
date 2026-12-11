package com.devclimb.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// KH-U-01. Handler của ResponseBodyEmitter là giao diện nội bộ của Spring, nên được giả lập bằng Proxy để ghi lại
// những gì được gửi và để tự gọi các callback onCompletion / onTimeout / onError như container servlet sẽ làm.
@Tag("unit")
class NotificationStreamRegistryTest {

	private static final int USER_ID = 1;
	private static final int OTHER_USER_ID = 2;

	private NotificationStreamRegistry registry;

	@BeforeEach
	void givenEmptyRegistry() {
		registry = new NotificationStreamRegistry();
	}

	// Một "tab" trình duyệt giả: ghi lại event đã nhận và giữ các callback mà emitter đã đăng ký.
	private static final class FakeConnection {
		final List<String> receivedText = new ArrayList<>();
		final List<Object> receivedObjects = new ArrayList<>();
		Runnable onCompletion;
		Runnable onTimeout;
		Consumer<Throwable> onError;
		boolean completed;
		boolean failSends;

		long eventsNamed(String name) {
			return receivedText.stream().filter(text -> text.contains("event:" + name)).count();
		}
	}

	private static FakeConnection attach(SseEmitter emitter) {
		FakeConnection connection = new FakeConnection();
		try {
			Class<?> handlerType = Class
					.forName("org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter$Handler");
			InvocationHandler behaviour = (proxy, method, arguments) -> {
				switch (method.getName()) {
					case "send" -> {
						if (connection.failSends) {
							throw new IOException("Broken pipe");
						}
						record(connection, arguments[0]);
					}
					case "complete" -> connection.completed = true;
					case "onCompletion" -> connection.onCompletion = (Runnable) arguments[0];
					case "onTimeout" -> connection.onTimeout = (Runnable) arguments[0];
					case "onError" -> {
						@SuppressWarnings("unchecked")
						Consumer<Throwable> callback = (Consumer<Throwable>) arguments[0];
						connection.onError = callback;
					}
					default -> {
					}
				}
				return null;
			};
			Object handler = Proxy.newProxyInstance(handlerType.getClassLoader(), new Class<?>[] { handlerType },
					behaviour);
			ReflectionTestUtils.invokeMethod(emitter, "initialize", handler);
		} catch (ClassNotFoundException exception) {
			throw new IllegalStateException(exception);
		}
		return connection;
	}

	private static void record(FakeConnection connection, Object sent) {
		if (sent instanceof Iterable<?> parts) {
			for (Object part : parts) {
				Object data = ReflectionTestUtils.getField(part, "data");
				if (data instanceof CharSequence text) {
					connection.receivedText.add(text.toString());
				} else {
					connection.receivedObjects.add(data);
				}
			}
		} else if (sent != null) {
			connection.receivedObjects.add(sent);
		}
	}

	private static NotificationDTO notification(int id) {
		return new NotificationDTO(id, "user1 mentioned you in a post", true, false, Instant.parse("2026-12-01T00:00:00Z"),
				1, "user1", null, 5, 10, "algorithms", null, null);
	}

	@Test
	void everyOpenTabOfTheSameUserReceivesTheNotification() {
		FakeConnection firstTab = attach(registry.register(USER_ID));
		FakeConnection secondTab = attach(registry.register(USER_ID));
		NotificationDTO notification = notification(7);

		registry.push(USER_ID, notification);

		assertThat(firstTab.eventsNamed("notification")).isEqualTo(1);
		assertThat(secondTab.eventsNamed("notification")).isEqualTo(1);
		assertThat(firstTab.receivedObjects).containsExactly(notification);
		assertThat(secondTab.receivedObjects).containsExactly(notification);
	}

	@Test
	void openingAStreamSendsAReadyEventFirst() {
		FakeConnection tab = attach(registry.register(USER_ID));

		assertThat(tab.eventsNamed("ready")).isEqualTo(1);
	}

	@Test
	void anotherUsersTabsAreNotNotified() {
		FakeConnection owner = attach(registry.register(USER_ID));
		FakeConnection stranger = attach(registry.register(OTHER_USER_ID));

		registry.push(USER_ID, notification(1));

		assertThat(owner.eventsNamed("notification")).isEqualTo(1);
		assertThat(stranger.eventsNamed("notification")).isZero();
	}

	@Test
	void pushingToAUserWithNoOpenTabDoesNothing() {
		registry.push(USER_ID, notification(1));
	}

	@Test
	void completedTabIsRemovedAndStopsReceiving() {
		FakeConnection closing = attach(registry.register(USER_ID));
		FakeConnection staying = attach(registry.register(USER_ID));

		closing.onCompletion.run();
		registry.push(USER_ID, notification(1));

		assertThat(closing.eventsNamed("notification")).isZero();
		assertThat(staying.eventsNamed("notification")).isEqualTo(1);
	}

	@Test
	void timedOutTabIsRemovedAndStopsReceiving() {
		FakeConnection timedOut = attach(registry.register(USER_ID));

		timedOut.onTimeout.run();
		registry.push(USER_ID, notification(1));

		assertThat(timedOut.eventsNamed("notification")).isZero();
	}

	@Test
	void erroredTabIsRemovedAndStopsReceiving() {
		FakeConnection errored = attach(registry.register(USER_ID));

		errored.onError.accept(new IOException("connection reset"));
		registry.push(USER_ID, notification(1));

		assertThat(errored.eventsNamed("notification")).isZero();
	}

	@Test
	void ioExceptionWhileSendingDropsOnlyTheBrokenTab() {
		FakeConnection broken = attach(registry.register(USER_ID));
		FakeConnection healthy = attach(registry.register(USER_ID));
		broken.failSends = true;

		registry.push(USER_ID, notification(1));
		broken.failSends = false;
		registry.push(USER_ID, notification(2));

		assertThat(broken.eventsNamed("notification")).isZero();
		assertThat(healthy.eventsNamed("notification")).isEqualTo(2);
	}

	@Test
	void sixthTabClosesTheOldestOne() {
		List<FakeConnection> tabs = new ArrayList<>();
		for (int index = 0; index < 5; index++) {
			tabs.add(attach(registry.register(USER_ID)));
		}

		FakeConnection newest = attach(registry.register(USER_ID));
		registry.push(USER_ID, notification(1));

		assertThat(tabs.get(0).completed).isTrue();
		assertThat(tabs.get(0).eventsNamed("notification")).isZero();
		assertThat(tabs.get(1).eventsNamed("notification")).isEqualTo(1);
		assertThat(newest.eventsNamed("notification")).isEqualTo(1);
	}

	@Test
	void closeAllCompletesEveryTabOfThatUserOnly() {
		FakeConnection firstTab = attach(registry.register(USER_ID));
		FakeConnection secondTab = attach(registry.register(USER_ID));
		FakeConnection otherUser = attach(registry.register(OTHER_USER_ID));

		registry.closeAll(USER_ID);
		registry.push(USER_ID, notification(1));
		registry.push(OTHER_USER_ID, notification(2));

		assertThat(firstTab.completed).isTrue();
		assertThat(secondTab.completed).isTrue();
		assertThat(otherUser.completed).isFalse();
		assertThat(firstTab.eventsNamed("notification")).isZero();
		assertThat(otherUser.eventsNamed("notification")).isEqualTo(1);
	}

	@Test
	void heartbeatReachesLiveTabsAndDropsDeadOnes() {
		FakeConnection live = attach(registry.register(USER_ID));
		FakeConnection dead = attach(registry.register(USER_ID));
		dead.failSends = true;

		registry.sendHeartbeat();
		dead.failSends = false;
		registry.push(USER_ID, notification(1));

		assertThat(live.receivedText).anyMatch(text -> text.contains("heartbeat"));
		assertThat(dead.eventsNamed("notification")).isZero();
		assertThat(live.eventsNamed("notification")).isEqualTo(1);
	}
}
