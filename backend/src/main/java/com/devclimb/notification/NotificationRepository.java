package com.devclimb.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {

	String DTO_SELECT = """
			select new com.devclimb.notification.NotificationDTO(n.id, n.content, n.important, n.read, n.createdAt,
				a.id, a.name, a.imageUrl, n.postId, n.communityId, c.name, n.puzzleId, n.contestId)
			from Notification n
			left join User a on a.id = n.actorId
			left join Community c on c.id = n.communityId
			""";

	// filtered=false là không lọc theo loại; không có chữ nào khớp thì phrase null cho ra null và bị bỏ qua trong OR.
	@Query(DTO_SELECT + """
			where n.recipientId = :recipientId and n.id < :before
				and (:filtered = false
					or n.content like concat('%', cast(:p1 as string), '%')
					or n.content like concat('%', cast(:p2 as string), '%')
					or n.content like concat('%', cast(:p3 as string), '%')
					or n.content like concat('%', cast(:p4 as string), '%')
					or n.content like concat('%', cast(:p5 as string), '%')
					or n.content like concat('%', cast(:p6 as string), '%')
					or n.content like concat('%', cast(:p7 as string), '%'))
				and (:unreadOnly = false or n.read = false)
				and n.createdAt >= :since
			order by n.id desc
			""")
	List<NotificationDTO> findPageByPhrases(@Param("recipientId") Integer recipientId, @Param("before") int before,
			@Param("filtered") boolean filtered, @Param("p1") String p1, @Param("p2") String p2,
			@Param("p3") String p3, @Param("p4") String p4, @Param("p5") String p5, @Param("p6") String p6,
			@Param("p7") String p7, @Param("unreadOnly") boolean unreadOnly, @Param("since") Instant since,
			Pageable pageable);

	// phrases rỗng nghĩa là không lọc theo loại; since phải khác null (truyền Instant.EPOCH để không giới hạn).
	default List<NotificationDTO> findPage(Integer recipientId, int before, List<String> phrases, boolean unreadOnly,
			Instant since, Pageable pageable) {
		String[] padded = new String[NotificationCategory.MAXIMUM_PHRASES];
		for (int index = 0; index < padded.length && index < phrases.size(); index++) {
			padded[index] = phrases.get(index);
		}
		return findPageByPhrases(recipientId, before, !phrases.isEmpty(), padded[0], padded[1], padded[2], padded[3],
				padded[4], padded[5], padded[6], unreadOnly, since, pageable);
	}

	@Query(DTO_SELECT + "where n.id = :id")
	Optional<NotificationDTO> findDtoById(@Param("id") Integer id);

	long countByRecipientIdAndReadFalse(Integer recipientId);

	// --- Tìm người nhận: gom vào đây để bộ phân phối chỉ cần một repository ---
	@Query("select uc.id.userId from UserCommunity uc where uc.id.communityId = :communityId and uc.member = true")
	List<Integer> findMemberIds(@Param("communityId") Integer communityId);

	@Query("""
			select r.id.userId from UserCommunityRole r
			join UserCommunity uc on uc.id.userId = r.id.userId and uc.id.communityId = r.id.communityId
			where r.id.communityId = :communityId and r.id.roleId in :roleIds and uc.member = true
			""")
	List<Integer> findMemberIdsWithRoles(@Param("communityId") Integer communityId,
			@Param("roleIds") java.util.Collection<Integer> roleIds);

	// Chỉ giữ người dùng còn hoạt động: tài khoản bị khoá không cần nhận thông báo mới.
	@Query("select u.id from User u where u.id in :userIds and u.active = true")
	List<Integer> filterActiveUserIds(@Param("userIds") java.util.Collection<Integer> userIds);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Notification n set n.read = true where n.id = :id and n.recipientId = :recipientId")
	int markRead(@Param("id") Integer id, @Param("recipientId") Integer recipientId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Notification n set n.read = true where n.recipientId = :recipientId and n.read = false")
	int markAllRead(@Param("recipientId") Integer recipientId);

	// Khoá theo giao dịch của PostgreSQL: khi hai phiên bản backend chạy chồng nhau lúc phát hành, chỉ một bên chạy job.
	@Query(value = "SELECT pg_try_advisory_xact_lock(:lockKey)", nativeQuery = true)
	boolean tryLockForScheduledJob(@Param("lockKey") long lockKey);

	// Dùng để không gửi thông báo like lần thứ hai cho cùng một bài.
	@Query("""
			select count(n) > 0 from Notification n
			where n.postId = :postId and n.content like concat('%', :phrase, '%')
			""")
	boolean existsForPostWithPhrase(@Param("postId") Integer postId, @Param("phrase") String phrase);

	// Bài gốc trong cộng đồng đã đủ tuổi, còn trong cửa sổ xử lý, có ít nhất một lượt thích.
	// Hàng trả về: post_id, user_id (tác giả), comm_id, số lượt thích.
	@Query(value = """
			SELECT p.post_id, p.user_id, p.comm_id, COUNT(r.user_id)
			FROM post p
			JOIN reaction r ON r.post_id = p.post_id AND r.reac_type = 'LIKE'
			WHERE p.post_parentid IS NULL AND p.comm_id IS NOT NULL
				AND p.post_createdat <= :olderThan AND p.post_createdat > :newerThan
			GROUP BY p.post_id, p.user_id, p.comm_id
			""", nativeQuery = true)
	List<Object[]> findPostsReadyForLikeSummary(@Param("olderThan") Instant olderThan,
			@Param("newerThan") Instant newerThan);
}
