package com.devclimb.language;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PuzzleLanguageRepository extends JpaRepository<PuzzleLanguage, PuzzleLanguageId> {

	// Nạp sẵn language trong 1 câu SQL để tránh LazyInitializationException và N+1 khi map sang PuzzleLanguageDTO.
	@Query("SELECT pl FROM PuzzleLanguage pl JOIN FETCH pl.language WHERE pl.puzzle.id = :puzzleId ORDER BY pl.language.id ASC")
	List<PuzzleLanguage> findByPuzzle_IdOrderByLanguage_IdAsc(@Param("puzzleId") Integer puzzleId);

	@Query("SELECT pl FROM PuzzleLanguage pl JOIN FETCH pl.language WHERE pl.puzzle.id IN :puzzleIds ORDER BY pl.puzzle.id ASC, pl.language.id ASC")
	List<PuzzleLanguage> findByPuzzle_IdInOrderByPuzzle_IdAscLanguage_IdAsc(@Param("puzzleIds") List<Integer> puzzleIds);
}
