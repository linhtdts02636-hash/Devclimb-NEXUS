package com.devclimb.notification;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// Điểm duy nhất các service gọi để phát thông báo. Sự kiện chỉ được xử lý sau khi giao dịch của hành động gốc đã
// commit, nên không có thông báo cho một bài đăng rồi bị rollback.
@Component
public class NotificationPublisher {

	private final ApplicationEventPublisher applicationEventPublisher;
	private final NotificationDispatcher dispatcher;

	public NotificationPublisher(ApplicationEventPublisher applicationEventPublisher,
			NotificationDispatcher dispatcher) {
		this.applicationEventPublisher = applicationEventPublisher;
		this.dispatcher = dispatcher;
	}

	public void publish(NotificationEvent event) {
		applicationEventPublisher.publishEvent(event);
	}

	// fallbackExecution: gọi ngoài giao dịch (ví dụ job định kỳ) thì xử lý ngay.
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	void onCommitted(NotificationEvent event) {
		dispatcher.dispatch(event);
	}
}
