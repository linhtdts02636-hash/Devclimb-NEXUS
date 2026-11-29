package com.devclimb.user;

import java.util.List;

import com.devclimb.puzzle.PuzzleDTO;

public record UserSolvedPuzzlePageDTO(
		List<PuzzleDTO> puzzles,
		long totalCount,
		boolean hasMore) {
}
