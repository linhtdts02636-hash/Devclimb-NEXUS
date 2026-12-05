package com.devclimb.home;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.neo4j.driver.Value;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

import com.devclimb.home.HomeSidebarResponse.TagCountDTO;
import com.devclimb.home.RecommendationModels.CommunityCandidate;
import com.devclimb.home.RecommendationModels.PostCandidate;
import com.devclimb.home.RecommendationModels.PuzzleCandidate;
import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.home.RecommendationModels.UserCandidate;
import com.devclimb.home.RecommendationModels.ViewerProfile;

// Truy vấn đồ thị Neo4j để lấy ngưỡng tối đa toàn cục, hồ sơ sở thích người xem, ứng viên và thẻ thịnh hành.
@Repository
public class Neo4jRecommendationRepository {

	private final Neo4jClient neo4jClient;

	public Neo4jRecommendationRepository(Neo4jClient neo4jClient) {
		this.neo4jClient = neo4jClient;
	}

	// Tính toán các ngưỡng tối đa toàn cục bằng các subquery độc lập (Neo4j 5.x) để tránh nhân chéo số dòng.
	public ScoringMaxes findScoringMaxes() {
		String cypher = """
				CALL () {
					OPTIONAL MATCH (:User)-[r:REACTS_TO {isLiked: true}]->(p:Post)
					WITH p, count(r) AS likes
					RETURN coalesce(max(likes), 1) AS maxPostLikes
				}
				CALL () {
					OPTIONAL MATCH (reply:Post)-[:REPLIES_TO]->(p:Post)
					WITH p, count(reply) AS comments
					RETURN coalesce(max(comments), 1) AS maxPostComments
				}
				CALL () {
					OPTIONAL MATCH (:User)-[s:SUBMITS]->(pz:Puzzle)
					WITH pz, count(s) AS submits
					RETURN coalesce(max(submits), 1) AS maxPuzzleSubmits
				}
				CALL () {
					OPTIONAL MATCH (f:User)-[:FOLLOWS]->(u:User)
					WITH u, count(f) AS followers
					RETURN coalesce(max(followers), 1) AS maxUserFollowers
				}
				CALL () {
					OPTIONAL MATCH (u:User)-[:SUBMITS {isSolved: true}]->(pz:Puzzle)
					WITH u, count(pz) AS solved
					RETURN coalesce(max(solved), 1) AS maxUserSolved
				}
				CALL () {
					OPTIONAL MATCH (m:User)-[:BELONGS_TO]->(c:Community)
					WITH c, count(m) AS members
					RETURN coalesce(max(members), 1) AS maxCommunityMembers
				}
				RETURN maxPostLikes, maxPostComments, maxPuzzleSubmits, maxUserFollowers, maxUserSolved, maxCommunityMembers
				""";

		return neo4jClient.query(cypher)
				.fetch()
				.one()
				.map(row -> new ScoringMaxes(
						Math.max(1L, toLong(row.get("maxPostLikes"), 1L)),
						Math.max(1L, toLong(row.get("maxPostComments"), 1L)),
						Math.max(1L, toLong(row.get("maxPuzzleSubmits"), 1L)),
						Math.max(1L, toLong(row.get("maxUserFollowers"), 1L)),
						Math.max(1L, toLong(row.get("maxUserSolved"), 1L)),
						Math.max(1L, toLong(row.get("maxCommunityMembers"), 1L))))
				.orElseGet(() -> new ScoringMaxes(1L, 1L, 1L, 1L, 1L, 1L));
	}

	// Tổng hợp vector sở thích người xem: tag từ bài viết đã thích, tag từ puzzle đã giải, độ khó trung bình, cộng đồng và danh sách follow.
	public ViewerProfile findViewerProfile(int userId) {
		String cypher = """
				OPTIONAL MATCH (u:User {id: $userId})
				OPTIONAL MATCH (u)-[:SUBMITS {isSolved: true}]->(sp:Puzzle)
				OPTIONAL MATCH (sp)-[:TAGGED_WITH]->(pt:Tag)
				OPTIONAL MATCH (u)-[:REACTS_TO {isLiked: true}]->(:Post)-[:TAGGED_WITH]->(postTag:Tag)
				OPTIONAL MATCH (u)-[:BELONGS_TO]->(c:Community)
				OPTIONAL MATCH (u)-[:FOLLOWS]->(f:User)
				RETURN
					collect(DISTINCT postTag.name) AS likedPostTags,
					collect(DISTINCT pt.name) AS solvedPuzzleTags,
					coalesce(avg(sp.difficulty), 0.0) AS avgSolvedDifficulty,
					collect(DISTINCT c.id) AS joinedCommunityIds,
					collect(DISTINCT f.id) AS followedUserIds
				""";

		return neo4jClient.query(cypher)
				.bind(userId).to("userId")
				.fetch()
				.one()
				.map(row -> {
					Set<String> likedPostTags = toStringSet(row.get("likedPostTags"));
					Set<String> solvedPuzzleTags = toStringSet(row.get("solvedPuzzleTags"));
					Set<String> allPreferred = new HashSet<>(likedPostTags);
					allPreferred.addAll(solvedPuzzleTags);
					return new ViewerProfile(
							userId,
							likedPostTags,
							solvedPuzzleTags,
							allPreferred,
							toDouble(row.get("avgSolvedDifficulty"), 0.0),
							toIntSet(row.get("joinedCommunityIds")),
							toIntSet(row.get("followedUserIds")));
				})
				.orElseGet(() -> new ViewerProfile(
						userId,
						Set.of(),
						Set.of(),
						Set.of(),
						0.0,
						Set.of(),
						Set.of()));
	}

	// Chỉ lấy bài viết gốc thuộc một cộng đồng (loại bỏ bình luận có REPLIES_TO và bài thảo luận puzzle không có PART_OF).
	public List<PostCandidate> findPostCandidates(int userId, List<Integer> seenPostIds, int limit) {
		String cypher = """
				MATCH (p:Post)-[:PART_OF]->(c:Community)
				WHERE NOT (p)-[:REPLIES_TO]->(:Post)
				  AND NOT p.id IN $seenIds
				OPTIONAL MATCH (author:User)-[:AUTHORS]->(p)
				OPTIONAL MATCH (p)-[:TAGGED_WITH]->(t:Tag)
				OPTIONAL MATCH (:User)-[r:REACTS_TO {isLiked: true}]->(p)
				OPTIONAL MATCH (reply:Post)-[:REPLIES_TO]->(p)
				OPTIONAL MATCH (viewer:User {id: $userId})
				WITH p, author, c,
					collect(DISTINCT t.name) AS tagNames,
					count(DISTINCT r) AS likeCount,
					count(DISTINCT reply) AS commentCount,
					CASE WHEN viewer IS NOT NULL AND author IS NOT NULL
						THEN exists((viewer)-[:FOLLOWS]->(author)) ELSE false END AS authorFollowed,
					CASE WHEN viewer IS NOT NULL AND c IS NOT NULL
						THEN exists((viewer)-[:BELONGS_TO]->(c)) ELSE false END AS inViewerCommunity,
					coalesce(p.createdAt, p.createdat) AS createdAt
				ORDER BY createdAt DESC, (likeCount + commentCount) DESC, p.id DESC
				LIMIT $limit
				RETURN
					p.id AS id,
					CASE WHEN createdAt IS NOT NULL THEN createdAt.epochMillis ELSE 0 END AS createdAtMs,
					author.id AS authorId,
					c.id AS communityId,
					tagNames,
					likeCount,
					commentCount,
					authorFollowed,
					inViewerCommunity
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenPostIds,
						"limit", limit))
				.fetchAs(PostCandidate.class)
				.mappedBy((typeSystem, record) -> new PostCandidate(
						record.get("id").asInt(),
						record.get("createdAtMs").asLong(0L),
						asNullableInt(record.get("authorId")),
						asNullableInt(record.get("communityId")),
						toStringList(record.get("tagNames")),
						record.get("likeCount").asLong(0L),
						record.get("commentCount").asLong(0L),
						record.get("authorFollowed").asBoolean(false),
						record.get("inViewerCommunity").asBoolean(false)))
				.all()
				.stream()
				.toList();
	}

	// Lấy puzzle chưa giải và chưa xuất hiện trong cache frontend (loại bỏ tiêu chí đã giải theo mục 2.5.1).
	public List<PuzzleCandidate> findPuzzleCandidates(int userId, List<Integer> seenPuzzleIds, int limit) {
		String cypher = """
				MATCH (p:Puzzle)
				WHERE NOT p.id IN $seenIds
				  AND NOT (:User {id: $userId})-[:SUBMITS {isSolved: true}]->(p)
				OPTIONAL MATCH (author:User)-[:CREATES]->(p)
				OPTIONAL MATCH (p)-[:PART_OF]->(c:Community)
				OPTIONAL MATCH (p)-[:TAGGED_WITH]->(t:Tag)
				OPTIONAL MATCH (:User)-[s:SUBMITS]->(p)
				OPTIONAL MATCH (viewer:User {id: $userId})
				OPTIONAL MATCH (viewer)-[vs:SUBMITS]->(p)
				WITH p, author, c,
					collect(DISTINCT t.name) AS tagNames,
					count(DISTINCT s) AS totalSubmits,
					count(DISTINCT CASE WHEN s.isSolved = true THEN s END) AS solvedSubmits,
					CASE WHEN viewer IS NOT NULL AND author IS NOT NULL
						THEN exists((viewer)-[:FOLLOWS]->(author)) ELSE false END AS authorFollowed,
					CASE WHEN viewer IS NOT NULL AND c IS NOT NULL
						THEN exists((viewer)-[:BELONGS_TO]->(c)) ELSE false END AS inViewerCommunity,
					coalesce(vs.isSolved, false) AS solvedByViewer,
					coalesce(p.createdAt, p.createdat) AS createdAt
				ORDER BY createdAt DESC, totalSubmits DESC, p.id DESC
				LIMIT $limit
				RETURN
					p.id AS id,
					coalesce(p.difficulty, 2) AS difficulty,
					CASE WHEN createdAt IS NOT NULL THEN createdAt.epochMillis ELSE 0 END AS createdAtMs,
					c.id AS communityId,
					tagNames,
					totalSubmits,
					solvedSubmits,
					authorFollowed,
					inViewerCommunity,
					solvedByViewer
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenPuzzleIds,
						"limit", limit))
				.fetchAs(PuzzleCandidate.class)
				.mappedBy((typeSystem, record) -> new PuzzleCandidate(
						record.get("id").asInt(),
						record.get("difficulty").asInt(2),
						record.get("createdAtMs").asLong(0L),
						asNullableInt(record.get("communityId")),
						toStringList(record.get("tagNames")),
						record.get("totalSubmits").asLong(0L),
						record.get("solvedSubmits").asLong(0L),
						record.get("authorFollowed").asBoolean(false),
						record.get("inViewerCommunity").asBoolean(false),
						record.get("solvedByViewer").asBoolean(false)))
				.all()
				.stream()
				.toList();
	}

	// Lấy ứng viên người dùng chưa được follow để tính điểm dựa trên mạng lưới theo dõi chung và tương tác.
	public List<UserCandidate> findUserCandidates(int userId, List<Integer> seenUserIds, int limit) {
		String cypher = """
				MATCH (u:User)
				WHERE u.id <> $userId
				  AND NOT u.id IN $seenIds
				  AND NOT (:User {id: $userId})-[:FOLLOWS]->(u)
				OPTIONAL MATCH (follower:User)-[:FOLLOWS]->(u)
				OPTIONAL MATCH (viewer:User {id: $userId})-[:FOLLOWS]->(mutual:User)-[:FOLLOWS]->(u)
				OPTIONAL MATCH (viewer)-[:REACTS_TO {isLiked: true}]->(likedPost:Post)<-[:AUTHORS]-(u)
				OPTIONAL MATCH (u)-[:SUBMITS {isSolved: true}]->(sp:Puzzle)
				OPTIONAL MATCH (u)-[:BELONGS_TO]->(c:Community)
				OPTIONAL MATCH (viewer)-[:BELONGS_TO]->(sharedComm:Community)<-[:BELONGS_TO]-(u)
				WITH u,
					count(DISTINCT follower) AS followerCount,
					count(DISTINCT mutual) AS mutualFollowCount,
					count(DISTINCT likedPost) AS likedPostCountByViewer,
					count(DISTINCT sp) AS solvedCount,
					count(DISTINCT sharedComm) AS sharedCommunityCount,
					count(DISTINCT c) AS communityCount,
					CASE WHEN viewer IS NOT NULL THEN exists((u)-[:FOLLOWS]->(viewer)) ELSE false END AS followsViewer
				ORDER BY followerCount DESC, solvedCount DESC, u.id DESC
				LIMIT $limit
				RETURN
					u.id AS id,
					followerCount,
					mutualFollowCount,
					likedPostCountByViewer,
					solvedCount,
					sharedCommunityCount,
					communityCount,
					followsViewer
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenUserIds,
						"limit", limit))
				.fetchAs(UserCandidate.class)
				.mappedBy((typeSystem, record) -> new UserCandidate(
						record.get("id").asInt(),
						record.get("followerCount").asLong(0L),
						record.get("mutualFollowCount").asLong(0L),
						record.get("likedPostCountByViewer").asLong(0L),
						record.get("solvedCount").asInt(0),
						record.get("sharedCommunityCount").asLong(0L),
						record.get("communityCount").asInt(0),
						record.get("followsViewer").asBoolean(false)))
				.all()
				.stream()
				.toList();
	}

	// Lấy cộng đồng mà người xem chưa tham gia để gợi ý theo tag, lượt thích và số thành viên đang follow.
	public List<CommunityCandidate> findCommunityCandidates(int userId, List<Integer> seenCommunityIds, int limit) {
		String cypher = """
				MATCH (c:Community)
				WHERE NOT c.id IN $seenIds
				  AND NOT (:User {id: $userId})-[:BELONGS_TO]->(c)
				OPTIONAL MATCH (c)-[:TAGGED_WITH]->(t:Tag)
				OPTIONAL MATCH (m:User)-[:BELONGS_TO]->(c)
				OPTIONAL MATCH (viewer:User {id: $userId})-[:REACTS_TO {isLiked: true}]->(lp:Post)-[:PART_OF]->(c)
				OPTIONAL MATCH (viewer)-[:FOLLOWS]->(fm:User)-[:BELONGS_TO]->(c)
				WITH c,
					collect(DISTINCT t.name) AS tagNames,
					count(DISTINCT lp) AS likedPostsInCommunity,
					count(DISTINCT m) AS memberCount,
					count(DISTINCT fm) AS followedMembersInCommunity
				ORDER BY memberCount DESC, c.id DESC
				LIMIT $limit
				RETURN
					c.id AS id,
					tagNames,
					likedPostsInCommunity,
					memberCount,
					followedMembersInCommunity
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenCommunityIds,
						"limit", limit))
				.fetchAs(CommunityCandidate.class)
				.mappedBy((typeSystem, record) -> new CommunityCandidate(
						record.get("id").asInt(),
						toStringList(record.get("tagNames")),
						record.get("likedPostsInCommunity").asLong(0L),
						record.get("memberCount").asLong(0L),
						record.get("followedMembersInCommunity").asLong(0L)))
				.all()
				.stream()
				.toList();
	}

	// Đếm số thực thể gắn với từng tag theo loại (puzzle/post) để hiển thị thẻ thịnh hành ở thanh bên phải.
	public List<TagCountDTO> findTrendingTags(String tagType, int limit) {
		String cypher = """
				MATCH (n)-[:TAGGED_WITH]->(t:Tag {type: $tagType})
				WHERE t.name IS NOT NULL
				WITH t.name AS label, count(DISTINCT n) AS usageCount
				ORDER BY usageCount DESC, label ASC
				LIMIT $limit
				RETURN label, usageCount
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of("tagType", tagType, "limit", limit))
				.fetchAs(TagCountDTO.class)
				.mappedBy((typeSystem, record) -> new TagCountDTO(
						record.get("label").asString(),
						record.get("usageCount").asLong(0L)))
				.all()
				.stream()
				.toList();
	}

	private static Integer asNullableInt(Value value) {
		return value == null || value.isNull() ? null : value.asInt();
	}

	private static long toLong(Object raw, long fallback) {
		if (raw instanceof Number number) {
			return number.longValue();
		}
		return fallback;
	}

	private static double toDouble(Object raw, double fallback) {
		if (raw instanceof Number number) {
			return number.doubleValue();
		}
		return fallback;
	}

	private static Set<String> toStringSet(Object raw) {
		Set<String> result = new HashSet<>();
		if (raw instanceof Collection<?> items) {
			for (Object item : items) {
				if (item != null) {
					String text = item.toString().trim().toLowerCase();
					if (!text.isEmpty()) {
						result.add(text);
					}
				}
			}
		}
		return result;
	}

	private static Set<Integer> toIntSet(Object raw) {
		Set<Integer> result = new HashSet<>();
		if (raw instanceof Collection<?> items) {
			for (Object item : items) {
				if (item instanceof Number number) {
					result.add(number.intValue());
				}
			}
		}
		return result;
	}

	private static List<String> toStringList(Value value) {
		if (value == null || value.isNull()) {
			return List.of();
		}
		return value.asList(v -> v.isNull() ? null : v.asString().trim().toLowerCase()).stream()
				.filter(s -> s != null && !s.isEmpty())
				.distinct()
				.toList();
	}
}
