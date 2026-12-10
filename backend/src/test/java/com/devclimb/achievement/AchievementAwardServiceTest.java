package com.devclimb.achievement;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.contest.PuzzleContestRepository;
import com.devclimb.contest.UserContestRepository;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của thành tích trao dịch vụ bằng JUnit 5 và Mockito.
class AchievementAwardServiceTest {

	@Mock
	private AchievementRepository achievementRepository;
	@Mock
	private UserContestRepository userContestRepository;
	@Mock
	private PuzzleContestRepository puzzleContestRepository;

	private AchievementAwardService service;

	@BeforeEach
	void setUp() {
		service = new AchievementAwardService(
				achievementRepository,
				userContestRepository,
				puzzleContestRepository);
	}

	// Tình huống: trao nếu eligible bỏ qua khi người dùng có không joined cuộc thi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void awardIfEligible_skipsWhenUserHasNotJoinedContest() {
		when(userContestRepository.existsByIdUserIdAndIdContestId(10, 5)).thenReturn(false);

		service.awardIfEligible(10, 5);

		verifyNoInteractions(achievementRepository, puzzleContestRepository);
	}

	// Tình huống: trao nếu eligible bỏ qua khi score below max. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void awardIfEligible_skipsWhenScoreBelowMax() {
		Achievement achievement = new Achievement(5, "Champion", "Reach max score", null);
		ReflectionTestUtils.setField(achievement, "id", 99);

		when(userContestRepository.existsByIdUserIdAndIdContestId(10, 5)).thenReturn(true);
		when(achievementRepository.findFirstByContestIdOrderByIdAsc(5)).thenReturn(Optional.of(achievement));
		when(puzzleContestRepository.sumScoreByContestId(5)).thenReturn(300L);
		when(userContestRepository.calculateUserContestPoints(10, 5)).thenReturn(200L);

		service.awardIfEligible(10, 5);

		verify(achievementRepository, never()).awardToUser(10, 99);
	}

	// Tình huống: trao nếu eligible awards khi joined và score reaches max. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void awardIfEligible_awardsWhenJoinedAndScoreReachesMax() {
		Achievement achievement = new Achievement(5, "Champion", "Reach max score", null);
		ReflectionTestUtils.setField(achievement, "id", 99);

		when(userContestRepository.existsByIdUserIdAndIdContestId(10, 5)).thenReturn(true);
		when(achievementRepository.findFirstByContestIdOrderByIdAsc(5)).thenReturn(Optional.of(achievement));
		when(puzzleContestRepository.sumScoreByContestId(5)).thenReturn(300L);
		when(userContestRepository.calculateUserContestPoints(10, 5)).thenReturn(300L);

		service.awardIfEligible(10, 5);

		verify(achievementRepository).awardToUser(10, 99);
	}

	// Tình huống: trao cho bài puzzle bài nộp kiểm tra joined đang hoạt động contests. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void awardForPuzzleSubmission_checksJoinedActiveContests() {
		Achievement achievement = new Achievement(5, "Champion", "Reach max score", null);
		ReflectionTestUtils.setField(achievement, "id", 99);

		when(puzzleContestRepository.findJoinedActiveContestIdsForPuzzle(eq(10), eq(7), any()))
				.thenReturn(List.of(5));
		when(userContestRepository.existsByIdUserIdAndIdContestId(10, 5)).thenReturn(true);
		when(achievementRepository.findFirstByContestIdOrderByIdAsc(5)).thenReturn(Optional.of(achievement));
		when(puzzleContestRepository.sumScoreByContestId(5)).thenReturn(100L);
		when(userContestRepository.calculateUserContestPoints(10, 5)).thenReturn(100L);

		service.awardForPuzzleSubmission(10, 7);

		verify(achievementRepository).awardToUser(10, 99);
	}
}
