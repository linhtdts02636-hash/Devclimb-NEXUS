package com.devclimb.notification;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.devclimb.community.CommunityRepository;
import com.devclimb.user.UserRepository;

// Biến một NotificationEvent thành các dòng notification cho từng người nhận rồi đẩy realtime.
// NotificationPublisher gọi thẳng vào đây sau khi giao dịch gốc commit, trong cùng luồng với request.
@Service
public class NotificationDispatcher {

	private static final Logger LOGGER = LoggerFactory.getLogger(NotificationDispatcher.class);

	private final NotificationRepository notificationRepository;
	private final NotificationSubscriptionRepository subscriptionRepository;
	private final UserRepository userRepository;
	private final CommunityRepository communityRepository;
	private final NotificationWriter notificationWriter;
	private final NotificationStreamRegistry streamRegistry;

	public NotificationDispatcher(NotificationRepository notificationRepository,
			NotificationSubscriptionRepository subscriptionRepository, UserRepository userRepository,
			CommunityRepository communityRepository, NotificationWriter notificationWriter,
			NotificationStreamRegistry streamRegistry) {
		this.notificationRepository = notificationRepository;
		this.subscriptionRepository = subscriptionRepository;
		this.userRepository = userRepository;
		this.communityRepository = communityRepository;
		this.notificationWriter = notificationWriter;
		this.streamRegistry = streamRegistry;
	}

	public void dispatch(NotificationEvent event) {
		try {
			List<Integer> recipients = resolveRecipients(event);
			if (recipients.isEmpty()) {
				return;
			}
			String content = event.kind().message(actorNameOf(event), subjectOf(event));
			List<Notification> notifications = recipients.stream()
					.map(recipientId -> new Notification(recipientId, event.actorId(), content,
							event.kind().isImportant(), event.postId(), event.communityId(), event.puzzleId(),
							event.contestId()))
					.toList();
			notificationWriter.write(notifications).forEach(streamRegistry::push);
		} catch (RuntimeException exception) {
			// Thông báo hỏng không được làm hỏng hành động gốc (đăng bài, theo dõi...) đã hoàn tất từ trước.
			LOGGER.error("Could not dispatch notification {}", event.kind(), exception);
		}
	}

	private List<Integer> resolveRecipients(NotificationEvent event) {
		Set<Integer> recipients = new LinkedHashSet<>(event.recipientIds());

		// Tập mở rộng (cả cộng đồng, vai trò, người đăng ký) chỉ gồm tài khoản còn hoạt động.
		Set<Integer> expanded = new LinkedHashSet<>();
		if (event.everyone() && event.communityId() != null) {
			expanded.addAll(notificationRepository.findMemberIds(event.communityId()));
		}
		if (!event.roleIds().isEmpty() && event.communityId() != null) {
			expanded.addAll(notificationRepository.findMemberIdsWithRoles(event.communityId(), event.roleIds()));
		}
		if (event.notifySubscribers()) {
			expanded.addAll(resolveSubscribers(event));
		}
		if (!expanded.isEmpty()) {
			recipients.addAll(notificationRepository.filterActiveUserIds(expanded));
		}

		recipients.remove(event.actorId());
		recipients.removeAll(event.excludedUserIds());
		if (!event.excludedRoleIds().isEmpty() && event.communityId() != null) {
			recipients.removeAll(
					notificationRepository.findMemberIdsWithRoles(event.communityId(), event.excludedRoleIds()));
		}
		return new ArrayList<>(recipients);
	}

	// Đăng ký cộng đồng chỉ còn hiệu lực khi người đó vẫn là thành viên (rời hoặc bị cấm thì không nhận nữa).
	// Chuông của tác giả với nội dung trong cộng đồng riêng tư cũng chỉ đến thành viên, để không lộ tên cộng đồng.
	private Set<Integer> resolveSubscribers(NotificationEvent event) {
		Set<Integer> subscribers = new LinkedHashSet<>();
		if (event.communityId() == null) {
			return subscribers;
		}
		Set<Integer> memberIds = new LinkedHashSet<>(notificationRepository.findMemberIds(event.communityId()));
		subscribers.addAll(subscriptionRepository.findSubscriberIds(SubscriptionTarget.COMMUNITY, event.communityId()));
		subscribers.retainAll(memberIds);
		if (event.actorId() != null) {
			List<Integer> bellSubscribers = subscriptionRepository.findSubscriberIds(SubscriptionTarget.USER,
					event.actorId());
			boolean isPublic = communityRepository.findById(event.communityId()).map(community -> community.isPublic())
					.orElse(false);
			for (Integer subscriberId : bellSubscribers) {
				if (isPublic || memberIds.contains(subscriberId)) {
					subscribers.add(subscriberId);
				}
			}
		}
		return subscribers;
	}

	private String actorNameOf(NotificationEvent event) {
		if (event.actorId() == null) {
			return null;
		}
		return userRepository.findById(event.actorId()).map(user -> user.getName()).orElse("Someone");
	}

	private String subjectOf(NotificationEvent event) {
		if (event.subject() != null) {
			return event.subject();
		}
		if (event.communityId() == null) {
			return null;
		}
		return communityRepository.findById(event.communityId()).map(community -> community.getName()).orElse(null);
	}
}
