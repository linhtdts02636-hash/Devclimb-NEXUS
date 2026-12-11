package com.devclimb.admin;

import java.util.List;

import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

// Thống kê toàn hệ thống bằng SQL thuần vì phải gom nhiều bảng không liên quan nhau trong một lần gọi.
@Repository
public class AdminStatsRepository {

	private static final String OVERVIEW_SQL = """
			SELECT
				(SELECT count(*) FROM users),
				(SELECT count(*) FROM users WHERE user_createdat >= now() - interval '7 days'),
				(SELECT count(*) FROM community),
				(SELECT count(*) FROM community WHERE comm_createdat >= now() - interval '7 days'),
				(SELECT count(*) FROM post WHERE post_parentid IS NULL),
				(SELECT count(*) FROM post WHERE post_parentid IS NOT NULL),
				(SELECT count(*) FROM submission),
				(SELECT count(*) FROM users WHERE NOT user_isactive),
				(SELECT count(*) FROM community WHERE NOT comm_isactive),
				(SELECT count(*) FROM warn WHERE warn_isactive AND warn_enddate > now())
			""";

	private static final String WARNS_BY_TYPE_SQL = """
			SELECT CAST(warn_type AS text), count(*) FROM warn
			WHERE warn_isactive AND warn_enddate > now()
			GROUP BY warn_type ORDER BY count(*) DESC
			""";

	@PersistenceContext
	private EntityManager entityManager;

	public AdminOverviewDTO loadOverview() {
		Object[] row = (Object[]) entityManager.createNativeQuery(OVERVIEW_SQL).getSingleResult();
		@SuppressWarnings("unchecked")
		List<Object[]> typeRows = entityManager.createNativeQuery(WARNS_BY_TYPE_SQL).getResultList();
		List<AdminOverviewDTO.WarnTypeCountDTO> warnsByType = typeRows.stream()
				.map(typeRow -> new AdminOverviewDTO.WarnTypeCountDTO((String) typeRow[0], ((Number) typeRow[1]).longValue()))
				.toList();
		return new AdminOverviewDTO(number(row[0]), number(row[1]), number(row[2]), number(row[3]), number(row[4]),
				number(row[5]), number(row[6]), number(row[7]), number(row[8]), number(row[9]), warnsByType);
	}

	// Mỗi ngày trong khoảng đều có một dòng (0 nếu không có gì) để biểu đồ không bị đứt quãng.
	public List<TimeseriesPointDTO> loadTimeseries(StatsMetric metric, int days) {
		String sql = "SELECT to_char(CAST(day.value AS date), 'YYYY-MM-DD'), count(t." + metric.idColumn() + ") "
				+ "FROM generate_series("
				+ "CAST((CAST(now() AT TIME ZONE 'UTC' AS date) - CAST(:daysBack AS integer)) AS timestamp), "
				+ "CAST(CAST(now() AT TIME ZONE 'UTC' AS date) AS timestamp), interval '1 day') AS day(value) "
				+ "LEFT JOIN " + metric.table() + " t ON CAST(t." + metric.timestampColumn()
				+ " AT TIME ZONE 'UTC' AS date) = CAST(day.value AS date) " + metric.extraCondition() + " "
				+ "GROUP BY day.value ORDER BY day.value";
		@SuppressWarnings("unchecked")
		List<Object[]> rows = entityManager.createNativeQuery(sql).setParameter("daysBack", days - 1).getResultList();
		return rows.stream().map(row -> new TimeseriesPointDTO((String) row[0], number(row[1]))).toList();
	}

	private long number(Object value) {
		return ((Number) value).longValue();
	}
}
