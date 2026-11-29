package com.devclimb.achievement;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.contest.PuzzleContestRepository;
import com.devclimb.contest.UserContestRepository;

@Service
public class AchievementAwardService {

	private final AchievementRepository achievementRepository;
	private final UserContestRepository userContestRepository;
	private final PuzzleContestRepository puzzleContestRepository;

	public AchievementAwardService(
			AchievementRepository achievementRepository,
			UserContestRepository userContestRepository,
			PuzzleContestRepository puzzleContestRepository) {
		this.achievementRepository = achievementRepository;
		this.userContestRepository = userContestRepository;
		this.puzzleContestRepository = puzzleContestRepository;
	}

	// Trao thành tích của cuộc thi khi người dùng đã tham gia và đạt đủ tổng điểm tối đa.
	@Transactional
	public void awardIfEligible(Integer userId, Integer contestId) {
		if (!userContestRepository.existsByIdUserIdAndIdContestId(userId, contestId)) {
			return;
		}
		Achievement achievement = achievementRepository.findFirstByContestIdOrderByIdAsc(contestId).orElse(null);
		if (achievement == null) {
			return;
		}
		long maxScore = puzzleContestRepository.sumScoreByContestId(contestId);
		if (maxScore <= 0) {
			return;
		}
		long userScore = userContestRepository.calculateUserContestPoints(userId, contestId);
		if (userScore >= maxScore) {
			achievementRepository.awardToUser(userId, achievement.getId());
		}
	}

	@Transactional
	public void awardForPuzzleSubmission(Integer userId, Integer puzzleId) {
		for (Integer contestId : puzzleContestRepository.findJoinedActiveContestIdsForPuzzle(
				userId, puzzleId, Instant.now())) {
			awardIfEligible(userId, contestId);
		}
	}
}
