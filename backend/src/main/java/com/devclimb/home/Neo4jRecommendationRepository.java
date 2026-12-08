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

	// Chỉ lấy bài viết gốc thuộc một cộng đồng, bỏ qua bài đã dislike; lọc trước top N*3 bài mới nhất để tránh đếm COUNT trên toàn đồ thị.
	public List<PostCandidate> findPostCandidates(int userId, List<Integer> seenPostIds, int limit) {
		int candidateLimit = Math.max(limit * 3, limit);
		String cypher = """
				MATCH (p:Post)-[:PART_OF]->(c:Community)
				WHERE NOT (p)-[:REPLIES_TO]->(:Post)
				  AND toInteger(p.id) IS NOT NULL
				  AND NOT toInteger(p.id) IN $seenIds
				  AND NOT (:User {id: $userId})-[:REACTS_TO {isLiked: false}]->(p)
				WITH p, c, coalesce(p.createdAt, p.createdat) AS createdAt
				ORDER BY createdAt DESC, toInteger(p.id) DESC
				LIMIT $candidateLimit
				OPTIONAL MATCH (author:User)-[:AUTHORS]->(p)
				OPTIONAL MATCH (viewer:User {id: $userId})
				WITH p, author, c, viewer, createdAt,
					COUNT { (:User)-[:REACTS_TO {isLiked: true}]->(p) } AS likeCount,
					COUNT { (:Post)-[:REPLIES_TO]->(p) } AS commentCount
				ORDER BY createdAt DESC, (likeCount + commentCount) DESC, toInteger(p.id) DESC
				LIMIT $limit
				RETURN
					toInteger(p.id) AS id,
					CASE WHEN createdAt IS NOT NULL THEN createdAt.epochMillis ELSE 0 END AS createdAtMs,
					author.id AS authorId,
					c.id AS communityId,
					COLLECT { MATCH (p)-[:TAGGED_WITH]->(t:Tag) RETURN DISTINCT t.name } AS tagNames,
					likeCount,
					commentCount,
					CASE WHEN viewer IS NOT NULL AND author IS NOT NULL
						THEN exists((viewer)-[:FOLLOWS]->(author)) ELSE false END AS authorFollowed,
					CASE WHEN viewer IS NOT NULL AND c IS NOT NULL
						THEN exists((viewer)-[:BELONGS_TO]->(c)) ELSE false END AS inViewerCommunity
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenPostIds,
						"candidateLimit", candidateLimit,
						"limit", limit))
				.fetchAs(PostCandidate.class)
				.mappedBy((typeSystem, record) -> new PostCandidate(
						asInt(record.get("id"), 0),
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

	// Lấy puzzle chưa giải và chưa xuất hiện ở frontend; lọc trước top N*3 puzzle mới nhất trước khi đếm lượt nộp.
	public List<PuzzleCandidate> findPuzzleCandidates(int userId, List<Integer> seenPuzzleIds, int limit) {
		int candidateLimit = Math.max(limit * 3, limit);
		String cypher = """
				MATCH (p:Puzzle)
				WHERE toInteger(p.id) IS NOT NULL
				  AND NOT toInteger(p.id) IN $seenIds
				  AND NOT (:User {id: $userId})-[:SUBMITS {isSolved: true}]->(p)
				WITH p, coalesce(p.createdAt, p.createdat) AS createdAt
				ORDER BY createdAt DESC, toInteger(p.id) DESC
				LIMIT $candidateLimit
				OPTIONAL MATCH (author:User)-[:CREATES]->(p)
				OPTIONAL MATCH (p)-[:PART_OF]->(c:Community)
				OPTIONAL MATCH (viewer:User {id: $userId})
				WITH p, author, c, viewer, createdAt,
					COUNT { (:User)-[:SUBMITS]->(p) } AS totalSubmits,
					COUNT { (:User)-[:SUBMITS {isSolved: true}]->(p) } AS solvedSubmits
				ORDER BY createdAt DESC, totalSubmits DESC, toInteger(p.id) DESC
				LIMIT $limit
				RETURN
					toInteger(p.id) AS id,
					CASE toUpper(toString(p.difficulty))
						WHEN 'EASY' THEN 1
						WHEN 'MEDIUM' THEN 2
						WHEN 'HARD' THEN 3
						ELSE coalesce(toInteger(p.difficulty), 2)
					END AS difficulty,
					CASE WHEN createdAt IS NOT NULL THEN createdAt.epochMillis ELSE 0 END AS createdAtMs,
					toInteger(c.id) AS communityId,
					COLLECT { MATCH (p)-[:TAGGED_WITH]->(t:Tag) RETURN DISTINCT t.name } AS tagNames,
					totalSubmits,
					solvedSubmits,
					CASE WHEN viewer IS NOT NULL AND author IS NOT NULL
						THEN exists((viewer)-[:FOLLOWS]->(author)) ELSE false END AS authorFollowed,
					CASE WHEN viewer IS NOT NULL AND c IS NOT NULL
						THEN exists((viewer)-[:BELONGS_TO]->(c)) ELSE false END AS inViewerCommunity,
					CASE WHEN viewer IS NOT NULL
						THEN exists((viewer)-[:SUBMITS {isSolved: true}]->(p)) ELSE false END AS solvedByViewer
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenPuzzleIds,
						"candidateLimit", candidateLimit,
						"limit", limit))
				.fetchAs(PuzzleCandidate.class)
				.mappedBy((typeSystem, record) -> new PuzzleCandidate(
						asInt(record.get("id"), 0),
						asInt(record.get("difficulty"), 2),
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

	// Lấy ứng viên người dùng chưa follow; dùng COUNT subquery sau LIMIT để tránh nhân chéo 6 OPTIONAL MATCH.
	public List<UserCandidate> findUserCandidates(int userId, List<Integer> seenUserIds, int limit) {
		String cypher = """
				MATCH (u:User)
				WHERE toInteger(u.id) IS NOT NULL
				  AND toInteger(u.id) <> $userId
				  AND NOT toInteger(u.id) IN $seenIds
				  AND NOT (:User {id: $userId})-[:FOLLOWS]->(u)
				OPTIONAL MATCH (viewer:User {id: $userId})
				WITH u, viewer,
					COUNT { (:User)-[:FOLLOWS]->(u) } AS followerCount,
					COUNT { (u)-[:SUBMITS {isSolved: true}]->(:Puzzle) } AS solvedCount
				ORDER BY followerCount DESC, solvedCount DESC, toInteger(u.id) DESC
				LIMIT $limit
				RETURN
					toInteger(u.id) AS id,
					followerCount,
					CASE WHEN viewer IS NOT NULL
						THEN COUNT { MATCH (viewer)-[:FOLLOWS]->(mutual:User)-[:FOLLOWS]->(u) RETURN DISTINCT mutual }
						ELSE 0 END AS mutualFollowCount,
					CASE WHEN viewer IS NOT NULL
						THEN COUNT { MATCH (viewer)-[:REACTS_TO {isLiked: true}]->(likedPost:Post)<-[:AUTHORS]-(u) RETURN DISTINCT likedPost }
						ELSE 0 END AS likedPostCountByViewer,
					solvedCount,
					CASE WHEN viewer IS NOT NULL
						THEN COUNT { MATCH (viewer)-[:BELONGS_TO]->(sharedComm:Community)<-[:BELONGS_TO]-(u) RETURN DISTINCT sharedComm }
						ELSE 0 END AS sharedCommunityCount,
					COUNT { (u)-[:BELONGS_TO]->(:Community) } AS communityCount,
					CASE WHEN viewer IS NOT NULL THEN exists((u)-[:FOLLOWS]->(viewer)) ELSE false END AS followsViewer
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenUserIds,
						"limit", limit))
				.fetchAs(UserCandidate.class)
				.mappedBy((typeSystem, record) -> new UserCandidate(
						asInt(record.get("id"), 0),
						record.get("followerCount").asLong(0L),
						record.get("mutualFollowCount").asLong(0L),
						record.get("likedPostCountByViewer").asLong(0L),
						asInt(record.get("solvedCount"), 0),
						record.get("sharedCommunityCount").asLong(0L),
						asInt(record.get("communityCount"), 0),
						record.get("followsViewer").asBoolean(false)))
				.all()
				.stream()
				.toList();
	}

	// Lấy cộng đồng chưa tham gia; chỉ gom tag và đếm tương tác sau LIMIT để tránh nhân chéo.
	public List<CommunityCandidate> findCommunityCandidates(int userId, List<Integer> seenCommunityIds, int limit) {
		String cypher = """
				MATCH (c:Community)
				WHERE toInteger(c.id) IS NOT NULL
				  AND NOT toInteger(c.id) IN $seenIds
				  AND NOT (:User {id: $userId})-[:BELONGS_TO]->(c)
				OPTIONAL MATCH (viewer:User {id: $userId})
				WITH c, viewer,
					COUNT { (:User)-[:BELONGS_TO]->(c) } AS memberCount
				ORDER BY memberCount DESC, toInteger(c.id) DESC
				LIMIT $limit
				RETURN
					toInteger(c.id) AS id,
					COLLECT { MATCH (c)-[:TAGGED_WITH]->(t:Tag) RETURN DISTINCT t.name } AS tagNames,
					CASE WHEN viewer IS NOT NULL
						THEN COUNT { MATCH (viewer)-[:REACTS_TO {isLiked: true}]->(lp:Post)-[:PART_OF]->(c) RETURN DISTINCT lp }
						ELSE 0 END AS likedPostsInCommunity,
					memberCount,
					CASE WHEN viewer IS NOT NULL
						THEN COUNT { MATCH (viewer)-[:FOLLOWS]->(fm:User)-[:BELONGS_TO]->(c) RETURN DISTINCT fm }
						ELSE 0 END AS followedMembersInCommunity
				""";

		return neo4jClient.query(cypher)
				.bindAll(Map.of(
						"userId", userId,
						"seenIds", seenCommunityIds,
						"limit", limit))
				.fetchAs(CommunityCandidate.class)
				.mappedBy((typeSystem, record) -> new CommunityCandidate(
						asInt(record.get("id"), 0),
						toStringList(record.get("tagNames")),
						record.get("likedPostsInCommunity").asLong(0L),
						record.get("memberCount").asLong(0L),
						record.get("followedMembersInCommunity").asLong(0L)))
				.all()
				.stream()
				.toList();
	}

	// Đếm số thực thể hợp lệ tạo trong 7 ngày gần nhất gắn với từng tag theo loại (puzzle/post) cho thanh bên phải.
	public List<TagCountDTO> findTrendingTags(String tagType, int limit) {
		String cypher = """
				MATCH (n)-[:TAGGED_WITH]->(t:Tag {type: $tagType})
				WHERE t.name IS NOT NULL
				  AND toInteger(n.id) IS NOT NULL
				  AND coalesce(n.createdAt, n.createdat) >= datetime() - duration({days: 7})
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

	// Ép kiểu an toàn cho các nút Neo4j cũ có thể lưu id hoặc độ khó ở dạng chuỗi.
	private static int asInt(Value value, int fallback) {
		Integer parsed = asNullableInt(value);
		return parsed != null ? parsed : fallback;
	}

	private static Integer asNullableInt(Value value) {
		if (value == null || value.isNull()) {
			return null;
		}
		return switch (value.type().name()) {
			case "INTEGER", "FLOAT" -> value.asInt();
			case "STRING" -> {
				String text = value.asString().trim();
				if (text.isEmpty()) {
					yield null;
				}
				yield switch (text.toUpperCase()) {
					case "EASY" -> 1;
					case "MEDIUM" -> 2;
					case "HARD" -> 3;
					default -> {
						try {
							yield Integer.parseInt(text);
						} catch (NumberFormatException ex) {
							yield null;
						}
					}
				};
			}
			default -> null;
		};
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
				} else if (item instanceof String text) {
					try {
						result.add(Integer.parseInt(text.trim()));
					} catch (NumberFormatException ignored) {
						// Bỏ qua giá trị chuỗi không phải số nguyên.
					}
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
