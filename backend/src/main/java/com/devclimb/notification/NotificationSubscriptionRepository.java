package com.devclimb.notification;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationSubscriptionRepository
		extends JpaRepository<NotificationSubscription, NotificationSubscriptionId> {

	// Thêm đăng ký, bỏ qua nếu đã có (idempotent).
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			INSERT INTO notification_subscription (nsub_userid, nsub_targettype, nsub_targetid)
			VALUES (:userId, :targetType, :targetId)
			ON CONFLICT DO NOTHING
			""", nativeQuery = true)
	void subscribe(@Param("userId") Integer userId, @Param("targetType") String targetType,
			@Param("targetId") Integer targetId);

	@Query("""
			select s.id.userId from NotificationSubscription s
			where s.id.targetType = :targetType and s.id.targetId = :targetId
			""")
	List<Integer> findSubscriberIds(@Param("targetType") SubscriptionTarget targetType,
			@Param("targetId") Integer targetId);
}
