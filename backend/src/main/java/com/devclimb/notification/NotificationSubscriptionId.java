package com.devclimb.notification;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public class NotificationSubscriptionId implements Serializable {

	@Column(name = "nsub_userid")
	private Integer userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "nsub_targettype")
	private SubscriptionTarget targetType;

	@Column(name = "nsub_targetid")
	private Integer targetId;

	protected NotificationSubscriptionId() {
	}

	public NotificationSubscriptionId(Integer userId, SubscriptionTarget targetType, Integer targetId) {
		this.userId = userId;
		this.targetType = targetType;
		this.targetId = targetId;
	}

	public Integer getUserId() {
		return userId;
	}

	public SubscriptionTarget getTargetType() {
		return targetType;
	}

	public Integer getTargetId() {
		return targetId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof NotificationSubscriptionId that)) {
			return false;
		}
		return Objects.equals(userId, that.userId) && targetType == that.targetType
				&& Objects.equals(targetId, that.targetId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(userId, targetType, targetId);
	}
}
