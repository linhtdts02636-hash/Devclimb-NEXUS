package com.devclimb.notification;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// Tách riêng việc ghi để giao dịch kết thúc xong rồi mới đẩy realtime; không có thông báo "ma" khi giao dịch lỗi.
@Component
public class NotificationWriter {

	private final NotificationRepository notificationRepository;

	public NotificationWriter(NotificationRepository notificationRepository) {
		this.notificationRepository = notificationRepository;
	}

	// Trả về thông báo vừa lưu theo id người nhận (mỗi người nhận một dòng cho mỗi sự kiện).
	// REQUIRES_NEW: được gọi từ callback AFTER_COMMIT, giao dịch gốc đã commit xong nên phải mở giao dịch mới, nếu không dòng không được lưu.
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Map<Integer, NotificationDTO> write(List<Notification> notifications) {
		Map<Integer, NotificationDTO> savedByRecipient = new LinkedHashMap<>();
		for (Notification saved : notificationRepository.saveAll(notifications)) {
			notificationRepository.findDtoById(saved.getId())
					.ifPresent(dto -> savedByRecipient.put(saved.getRecipientId(), dto));
		}
		return savedByRecipient;
	}
}
