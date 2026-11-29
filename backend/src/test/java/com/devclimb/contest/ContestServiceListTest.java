package com.devclimb.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.achievement.AchievementRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.ptag.PtagPuzzleRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.ImageUploadService;

@ExtendWith(MockitoExtension.class)
class ContestServiceListTest {

	@Mock
	private ContestRepository contestRepository;
	@Mock
	private PuzzleContestRepository puzzleContestRepository;
	@Mock
	private UserContestRepository userContestRepository;
	@Mock
	private AchievementRepository achievementRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private PuzzleLanguageRepository puzzleLanguageRepository;
	@Mock
	private PtagPuzzleRepository ptagPuzzleRepository;
	@Mock
	private SubmissionRepository submissionRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private ImageUploadService imageUploadService;

	private ContestService contestService;

	@BeforeEach
	void setUp() {
		contestService = new ContestService(
				contestRepository,
				puzzleContestRepository,
				userContestRepository,
				achievementRepository,
				authenticationService,
				puzzleLanguageRepository,
				ptagPuzzleRepository,
				submissionRepository,
				communityRepository,
				communityAccessService,
				imageUploadService);
	}

	@Test
	void listContests_clampsPageAndSize_andEnrichesCounts() {
		Community community = new Community("algo-club", "shoutout", true, "", "");
		ReflectionTestUtils.setField(community, "id", 10);
		Contest contest = new Contest(community, "Round 1", "Body", "", Instant.now(), Instant.now().plusSeconds(3600));
		ReflectionTestUtils.setField(contest, "id", 55);

		PageRequest expectedPageable = PageRequest.of(0, 20);
		when(contestRepository.findPageOrdered(expectedPageable))
				.thenReturn(new SliceImpl<>(List.of(contest), expectedPageable, true));
		when(userContestRepository.countByContestIds(List.of(55)))
				.thenReturn(List.<Object[]>of(new Object[] { 55, 14L }));
		when(puzzleContestRepository.countByContestIds(List.of(55)))
				.thenReturn(List.<Object[]>of(new Object[] { 55, 4L }));

		ContestPageDTO result = contestService.listContests(null, -2, 99);

		verify(contestRepository).findPageOrdered(expectedPageable);
		assertThat(result.hasMore()).isTrue();
		assertThat(result.contests()).hasSize(1);
		assertThat(result.contests().get(0).registeredCount()).isEqualTo(14L);
		assertThat(result.contests().get(0).puzzleCount()).isEqualTo(4L);
	}

	@Test
	void listContests_filtersByCommunityId_whenProvided() {
		when(contestRepository.findPageByCommunityIdOrdered(eq(10), any(PageRequest.class)))
				.thenReturn(new SliceImpl<>(List.of(), PageRequest.of(1, 6), false));

		ContestPageDTO result = contestService.listContests(10, 1, 6);

		verify(contestRepository).findPageByCommunityIdOrdered(10, PageRequest.of(1, 6));
		assertThat(result.contests()).isEmpty();
		assertThat(result.hasMore()).isFalse();
	}
}
