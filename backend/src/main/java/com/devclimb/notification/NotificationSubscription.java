package com.devclimb.notification;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "notification_subscription")
public class NotificationSubscription {

	@EmbeddedId
	private NotificationSubscriptionId id;

	protected NotificationSubscription() {
	}

	public NotificationSubscription(Integer userId, SubscriptionTarget targetType, Integer targetId) {
		this.id = new NotificationSubscriptionId(userId, targetType, targetId);
	}

	public NotificationSubscriptionId getId() {
		return id;
	}
}
