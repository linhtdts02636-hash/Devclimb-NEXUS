package com.devclimb.submission;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubmissionRepository extends JpaRepository<Submission, Integer> {

	// Tổng số lần nộp bài ở mọi trạng thái, dùng cho successRate all-time.
	@Query("select count(s) from Submission s")
	long countAllSubmissions();

	// ACCEPTED là trạng thái duy nhất do overallStatus() ghi khi mọi test case đều pass.
	@Query(value = "SELECT COUNT(*) FROM submission WHERE subm_status = 'ACCEPTED'", nativeQuery = true)
	long countSuccessfulSubmissions();

	// Số attempt trong một khoảng thời gian; dùng cho current và kỳ trước của trend submissions.
	@Query("select count(s) from Submission s where s.submittedAt >= :from and s.submittedAt < :to")
	long countSubmissionsBetween(@Param("from") Instant from, @Param("to") Instant to);

	// Chuỗi ngày cho sparkline/chart; group theo ngày Việt Nam để khớp range của dashboard.
	@Query(value = """
			SELECT to_char((s.subm_date AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, 'YYYY-MM-DD') AS day,
			       COUNT(*) AS cnt
			FROM submission s
			WHERE s.subm_date >= (CAST(:fromDate AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			  AND s.subm_date < (CAST(:toDateExclusive AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			GROUP BY day
			ORDER BY day ASC
			""", nativeQuery = true)
	List<Object[]> countDailySubmissionsBetween(
			@Param("fromDate") String fromDate,
			@Param("toDateExclusive") String toDateExclusive);

	// Lấy danh sách ID các bài toán mà người dùng đã giải thành công (ACCEPTED)
	@Query(value = "SELECT DISTINCT s.puzz_id FROM submission s WHERE s.user_id = :userId AND s.subm_status = 'ACCEPTED' AND s.puzz_id IN :puzzleIds", nativeQuery = true)
	Set<Integer> findSolvedPuzzleIds(@Param("userId") Integer userId, @Param("puzzleIds") Collection<Integer> puzzleIds);

	// Lấy toàn bộ bài nộp của người dùng cho một puzzle (mới nhất trước) để hiển thị SubmissionCard và kiểm tra đã giải.
	@Query("""
			select new com.devclimb.submission.SubmissionCardDTO(s.status, s.time, s.submittedAt, s.code)
			from Submission s
			where s.user.id = :userId and s.puzzle.id = :puzzleId
			order by s.id desc
			""")
	List<SubmissionCardDTO> findCardsByUserAndPuzzle(
			@Param("userId") Integer userId,
			@Param("puzzleId") Integer puzzleId);

	@Query(value = "SELECT COUNT(*) FROM submission WHERE user_id = :userId", nativeQuery = true)
	long countTotalByUserId(@Param("userId") Integer userId);

	@Query(value = "SELECT COUNT(*) FROM submission WHERE user_id = :userId AND subm_status = 'ACCEPTED'", nativeQuery = true)
	long countAcceptedByUserId(@Param("userId") Integer userId);

	@Query(value = "SELECT COUNT(DISTINCT puzz_id) FROM submission WHERE user_id = :userId AND subm_status = 'ACCEPTED'", nativeQuery = true)
	long countDistinctSolvedPuzzlesByUserId(@Param("userId") Integer userId);

	// Các năm có submission của người dùng (UTC) để hiển thị trong bộ lọc heatmap.
	@Query(value = """
			SELECT DISTINCT EXTRACT(YEAR FROM subm_date AT TIME ZONE 'UTC')::int AS yr
			FROM submission
			WHERE user_id = :userId
			ORDER BY yr DESC
			""", nativeQuery = true)
	List<Integer> findDistinctSubmissionYears(@Param("userId") Integer userId);

	// Các ngày (UTC) có ít nhất 1 submission để tính streak hiện tại và streak dài nhất.
	@Query(value = """
			SELECT DISTINCT to_char((subm_date AT TIME ZONE 'UTC')::date, 'YYYY-MM-DD') AS day
			FROM submission
			WHERE user_id = :userId
			ORDER BY day DESC
			""", nativeQuery = true)
	List<String> findDistinctSubmissionDates(@Param("userId") Integer userId);

	// Dữ liệu heatmap theo từng ngày trong năm được chọn.
	@Query(value = """
			SELECT to_char((subm_date AT TIME ZONE 'UTC')::date, 'YYYY-MM-DD') AS day, COUNT(*) AS cnt
			FROM submission
			WHERE user_id = :userId
			  AND EXTRACT(YEAR FROM subm_date AT TIME ZONE 'UTC')::int = :year
			GROUP BY day
			ORDER BY day ASC
			""", nativeQuery = true)
	List<Object[]> findHeatmapByUserIdAndYear(@Param("userId") Integer userId, @Param("year") int year);

	// Top puzzle đã giải gần nhất của người dùng.
	@Query(value = """
			SELECT s.puzz_id
			FROM submission s
			WHERE s.user_id = :userId AND s.subm_status = 'ACCEPTED'
			GROUP BY s.puzz_id
			ORDER BY MAX(s.subm_date) DESC
			LIMIT :limit
			""", nativeQuery = true)
	List<Integer> findRecentSolvedPuzzleIds(@Param("userId") Integer userId, @Param("limit") int limit);

	// Thống kê số bài đã giải theo từng ngôn ngữ (dựa trên submission.lang_id).
	@Query(value = """
			SELECT l.lang_name, COUNT(*) AS cnt
			FROM (
				SELECT DISTINCT s.puzz_id, s.lang_id
				FROM submission s
				WHERE s.user_id = :userId AND s.subm_status = 'ACCEPTED'
			) solved
			JOIN language l ON l.lang_id = solved.lang_id
			GROUP BY l.lang_name
			ORDER BY cnt DESC, l.lang_name ASC
			""", nativeQuery = true)
	List<Object[]> findLanguageBreakdownByUserId(@Param("userId") Integer userId);

	// Thống kê số bài đã giải theo độ khó.
	@Query(value = """
			SELECT p.puzz_difficulty::text, COUNT(*) AS cnt
			FROM (
				SELECT DISTINCT s.puzz_id
				FROM submission s
				WHERE s.user_id = :userId AND s.subm_status = 'ACCEPTED'
			) solved
			JOIN puzzle p ON p.puzz_id = solved.puzz_id
			GROUP BY p.puzz_difficulty
			""", nativeQuery = true)
	List<Object[]> findDifficultyBreakdownByUserId(@Param("userId") Integer userId);

	// Top tag của các puzzle đã giải, sắp xếp giảm dần theo số lượng.
	@Query(value = """
			SELECT t.ptag_name, COUNT(*) AS cnt
			FROM (
				SELECT DISTINCT s.puzz_id
				FROM submission s
				WHERE s.user_id = :userId AND s.subm_status = 'ACCEPTED'
			) solved
			JOIN ptag_puzzle pp ON pp.puzz_id = solved.puzz_id
			JOIN ptag t ON t.ptag_id = pp.ptag_id
			GROUP BY t.ptag_id, t.ptag_name
			ORDER BY cnt DESC, t.ptag_name ASC
			LIMIT :limit
			""", nativeQuery = true)
	List<Object[]> findTopSolvedTagsByUserId(@Param("userId") Integer userId, @Param("limit") int limit);

	// Danh sách puzzle đã giải có tìm kiếm và lọc độ khó cho tab Solved Puzzles.
	@Query(value = """
			SELECT s.puzz_id
			FROM submission s
			JOIN puzzle p ON p.puzz_id = s.puzz_id
			WHERE s.user_id = :userId
			  AND s.subm_status = 'ACCEPTED'
			  AND (:difficulty = '' OR p.puzz_difficulty::text = :difficulty)
			  AND (:query = '' OR p.puzz_title ILIKE CONCAT('%', :query, '%') OR p.puzz_content ILIKE CONCAT('%', :query, '%'))
			GROUP BY s.puzz_id
			ORDER BY MAX(s.subm_date) DESC
			LIMIT :limit OFFSET :offset
			""", nativeQuery = true)
	List<Integer> findSolvedPuzzleIdsFiltered(
			@Param("userId") Integer userId,
			@Param("query") String query,
			@Param("difficulty") String difficulty,
			@Param("limit") int limit,
			@Param("offset") int offset);

	@Query(value = """
			SELECT COUNT(DISTINCT s.puzz_id)
			FROM submission s
			JOIN puzzle p ON p.puzz_id = s.puzz_id
			WHERE s.user_id = :userId
			  AND s.subm_status = 'ACCEPTED'
			  AND (:difficulty = '' OR p.puzz_difficulty::text = :difficulty)
			  AND (:query = '' OR p.puzz_title ILIKE CONCAT('%', :query, '%') OR p.puzz_content ILIKE CONCAT('%', :query, '%'))
			""", nativeQuery = true)
	long countSolvedPuzzlesFiltered(
			@Param("userId") Integer userId,
			@Param("query") String query,
			@Param("difficulty") String difficulty);

}
