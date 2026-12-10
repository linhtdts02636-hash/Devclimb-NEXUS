package com.devclimb.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.neo4j.driver.Record;
import org.neo4j.driver.Value;
import org.neo4j.driver.Values;
import org.neo4j.driver.types.TypeSystem;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.neo4j.core.Neo4jClient;

import com.devclimb.home.HomeSidebarResponse.TagCountDTO;
import com.devclimb.home.RecommendationModels.CommunityCandidate;
import com.devclimb.home.RecommendationModels.PostCandidate;
import com.devclimb.home.RecommendationModels.PuzzleCandidate;
import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.home.RecommendationModels.UserCandidate;
import com.devclimb.home.RecommendationModels.ViewerProfile;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.puzzle.PuzzleRepository;

// Kiểm thử truy vấn Cypher & ánh xạ bản ghi Neo4jRecommendationRepository cùng hợp đồng JOIN FETCH JPA (LI-I-02).
@Tag("unit")
class Neo4jRecommendationRepositoryTest {

	@Test
	void candidateQueries_enforceNumericIdFilterAndMapRecords() {
		Neo4jClient client = mock(Neo4jClient.class);
		Neo4jRecommendationRepository repo = new Neo4jRecommendationRepository(client);

		// 1. PostCandidate
		Record postRecord = mock(Record.class);
		when(postRecord.get("id")).thenReturn(Values.value(101L));
		when(postRecord.get("createdAtMs")).thenReturn(Values.value(1700000000000L));
		when(postRecord.get("authorId")).thenReturn(Values.value("20"));
		when(postRecord.get("communityId")).thenReturn(Values.NULL);
		when(postRecord.get("tagNames")).thenReturn(Values.value(List.of("java", "spring")));
		when(postRecord.get("likeCount")).thenReturn(Values.value(5L));
		when(postRecord.get("commentCount")).thenReturn(Values.value(2L));
		when(postRecord.get("authorFollowed")).thenReturn(Values.value(true));
		when(postRecord.get("inViewerCommunity")).thenReturn(Values.value(false));

		ArgumentCaptor<String> postCypher = stubMappingQuery(client, PostCandidate.class, List.of(postRecord));
		List<PostCandidate> posts = repo.findPostCandidates(1, List.of(99), 10);
		assertThat(postCypher.getValue()).contains("toInteger(p.id) IS NOT NULL");
		assertThat(posts).hasSize(1);
		assertThat(posts.getFirst().id()).isEqualTo(101);
		assertThat(posts.getFirst().authorId()).isEqualTo(20);
		assertThat(posts.getFirst().communityId()).isNull();

		// 2. PuzzleCandidate
		Record puzzleRecord = mock(Record.class);
		when(puzzleRecord.get("id")).thenReturn(Values.value(201L));
		when(puzzleRecord.get("difficulty")).thenReturn(Values.value("HARD"));
		when(puzzleRecord.get("createdAtMs")).thenReturn(Values.value(1700000000000L));
		when(puzzleRecord.get("communityId")).thenReturn(Values.value(10L));
		when(puzzleRecord.get("tagNames")).thenReturn(Values.value(List.of("dp")));
		when(puzzleRecord.get("totalSubmits")).thenReturn(Values.value(12L));
		when(puzzleRecord.get("solvedSubmits")).thenReturn(Values.value(6L));
		when(puzzleRecord.get("authorFollowed")).thenReturn(Values.value(false));
		when(puzzleRecord.get("inViewerCommunity")).thenReturn(Values.value(true));
		when(puzzleRecord.get("solvedByViewer")).thenReturn(Values.value(false));

		ArgumentCaptor<String> puzzleCypher = stubMappingQuery(client, PuzzleCandidate.class, List.of(puzzleRecord));
		List<PuzzleCandidate> puzzles = repo.findPuzzleCandidates(1, List.of(), 10);
		assertThat(puzzleCypher.getValue()).contains("toInteger(p.id) IS NOT NULL");
		assertThat(puzzles.getFirst().difficulty()).isEqualTo(3);

		// 3. UserCandidate
		Record userRecord = mock(Record.class);
		when(userRecord.get("id")).thenReturn(Values.value(301L));
		when(userRecord.get("followerCount")).thenReturn(Values.value(8L));
		when(userRecord.get("mutualFollowCount")).thenReturn(Values.value(2L));
		when(userRecord.get("likedPostCountByViewer")).thenReturn(Values.value(1L));
		when(userRecord.get("solvedCount")).thenReturn(Values.value(4L));
		when(userRecord.get("sharedCommunityCount")).thenReturn(Values.value(1L));
		when(userRecord.get("communityCount")).thenReturn(Values.value(3L));
		when(userRecord.get("followsViewer")).thenReturn(Values.value(true));

		ArgumentCaptor<String> userCypher = stubMappingQuery(client, UserCandidate.class, List.of(userRecord));
		List<UserCandidate> users = repo.findUserCandidates(1, List.of(), 5);
		assertThat(userCypher.getValue()).contains("toInteger(u.id) IS NOT NULL");
		assertThat(users.getFirst().id()).isEqualTo(301);

		// 4. CommunityCandidate
		Record commRecord = mock(Record.class);
		when(commRecord.get("id")).thenReturn(Values.value(401L));
		when(commRecord.get("tagNames")).thenReturn(Values.value(List.of("algorithms")));
		when(commRecord.get("likedPostsInCommunity")).thenReturn(Values.value(3L));
		when(commRecord.get("memberCount")).thenReturn(Values.value(50L));
		when(commRecord.get("followedMembersInCommunity")).thenReturn(Values.value(2L));

		ArgumentCaptor<String> commCypher = stubMappingQuery(client, CommunityCandidate.class, List.of(commRecord));
		List<CommunityCandidate> comms = repo.findCommunityCandidates(1, List.of(), 5);
		assertThat(commCypher.getValue()).contains("toInteger(c.id) IS NOT NULL");
		assertThat(comms.getFirst().id()).isEqualTo(401);
	}

	@Test
	void findTrendingTags_limitsToSevenDays_and_fetchQueriesMapProfileAndMaxes() {
		// Tag thịnh hành phải lọc trong 7 ngày gần nhất và bỏ qua các nút mock ID dạng chuỗi.
		Neo4jClient client = mock(Neo4jClient.class);
		Neo4jRecommendationRepository repo = new Neo4jRecommendationRepository(client);

		Record tagRecord = mock(Record.class);
		when(tagRecord.get("label")).thenReturn(Values.value("dp"));
		when(tagRecord.get("usageCount")).thenReturn(Values.value(9L));

		ArgumentCaptor<String> tagCypher = stubMappingQuery(client, TagCountDTO.class, List.of(tagRecord));
		List<TagCountDTO> tags = repo.findTrendingTags("puzzle", 6);
		assertThat(tagCypher.getValue()).contains("duration({days: 7})").contains("toInteger(n.id) IS NOT NULL");
		assertThat(tags).containsExactly(new TagCountDTO("dp", 9L));

		// Stub chuỗi fluent Neo4jClient: query -> bind/fetch -> one để giả lập dữ liệu Neo4j không cần kết nối thật.
		Neo4jClient.UnboundRunnableSpec spec = mock(Neo4jClient.UnboundRunnableSpec.class);
		Neo4jClient.OngoingBindSpec<Integer, Neo4jClient.RunnableSpec> bindSpec = mock(Neo4jClient.OngoingBindSpec.class);
		Neo4jClient.RunnableSpec runnable = mock(Neo4jClient.RunnableSpec.class);
		Neo4jClient.MappingSpec<Map<String, Object>> mapSpec = mock(Neo4jClient.MappingSpec.class);
		when(client.query(anyString())).thenReturn(spec);
		when(spec.fetch()).thenReturn(mapSpec);
		when(mapSpec.one()).thenReturn(Optional.of(Map.of(
				"maxPostLikes", 12L,
				"maxPostComments", 4L,
				"maxPuzzleSubmits", 20L,
				"maxUserFollowers", 9L,
				"maxUserSolved", 15L,
				"maxCommunityMembers", 30L)));

		ScoringMaxes maxes = repo.findScoringMaxes();
		assertThat(maxes.maxPostLikes()).isEqualTo(12L);
		assertThat(maxes.maxCommunityMembers()).isEqualTo(30L);

		when(spec.bind(1)).thenReturn(bindSpec);
		when(bindSpec.to("userId")).thenReturn(runnable);
		when(runnable.fetch()).thenReturn(mapSpec);
		when(mapSpec.one()).thenReturn(Optional.of(Map.of(
				"likedPostTags", List.of("java"),
				"solvedPuzzleTags", List.of("dp"),
				"avgSolvedDifficulty", 2.5,
				"joinedCommunityIds", List.of(10L, "bad-id"),
				"followedUserIds", List.of(20L))));

		ViewerProfile profile = repo.findViewerProfile(1);
		assertThat(profile.allPreferredTags()).containsExactlyInAnyOrder("java", "dp");
		assertThat(profile.joinedCommunityIds()).containsExactly(10);
		assertThat(profile.followedUserIds()).containsExactly(20);
	}

	@Test
	void jpaRepositories_declareJoinFetchQueriesForLazyRelations() throws NoSuchMethodException {
		// Đảm bảo câu truy vấn dùng JOIN FETCH để tránh LazyInitializationException khi chạy trên virtual thread.
		Query puzzleQuery = PuzzleRepository.class
				.getMethod("findAllWithCommunityAndAuthorByIdIn", List.class)
				.getAnnotation(Query.class);
		Query langQuery = PuzzleLanguageRepository.class
				.getMethod("findByPuzzle_IdInOrderByPuzzle_IdAscLanguage_IdAsc", List.class)
				.getAnnotation(Query.class);

		assertThat(puzzleQuery.value()).contains("JOIN FETCH p.community").contains("JOIN FETCH p.author");
		assertThat(langQuery.value()).contains("JOIN FETCH pl.language");
	}

	@SuppressWarnings("unchecked")
	private static <T> ArgumentCaptor<String> stubMappingQuery(Neo4jClient client, Class<T> type, List<Record> records) {
		// Stub chuỗi fluent Neo4jClient: query -> bind/fetch -> one để giả lập dữ liệu Neo4j không cần kết nối thật.
		Neo4jClient.UnboundRunnableSpec spec = mock(Neo4jClient.UnboundRunnableSpec.class);
		Neo4jClient.RunnableSpec boundSpec = mock(Neo4jClient.RunnableSpec.class);
		Neo4jClient.MappingSpec<T> mappingSpec = mock(Neo4jClient.MappingSpec.class);
		Neo4jClient.RecordFetchSpec<T> fetchSpec = mock(Neo4jClient.RecordFetchSpec.class);

		ArgumentCaptor<String> cypherCaptor = ArgumentCaptor.forClass(String.class);
		when(client.query(cypherCaptor.capture())).thenReturn(spec);
		when(spec.bindAll(anyMap())).thenReturn(boundSpec);
		when(boundSpec.fetchAs(type)).thenReturn(mappingSpec);
		when(mappingSpec.mappedBy(any())).thenAnswer(inv -> {
			BiFunction<TypeSystem, org.neo4j.driver.Record, T> mapper = inv.getArgument(0);
			Collection<T> mapped = records.stream().map(r -> mapper.apply(null, r)).toList();
			when(fetchSpec.all()).thenReturn(mapped);
			return fetchSpec;
		});
		return cypherCaptor;
	}
}
