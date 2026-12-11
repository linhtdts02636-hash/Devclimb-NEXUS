package com.devclimb.admin;

import java.util.Locale;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;

// Danh sách trắng bảng/cột dùng để dựng SQL biểu đồ; giá trị này không bao giờ lấy trực tiếp từ người dùng.
public enum StatsMetric {
	USERS("users", "user_id", "user_createdat", ""),
	COMMUNITIES("community", "comm_id", "comm_createdat", ""),
	POSTS("post", "post_id", "post_createdat", "AND t.post_parentid IS NULL"),
	COMMENTS("post", "post_id", "post_createdat", "AND t.post_parentid IS NOT NULL"),
	SUBMISSIONS("submission", "subm_id", "subm_date", "");

	private final String table;
	private final String idColumn;
	private final String timestampColumn;
	private final String extraCondition;

	StatsMetric(String table, String idColumn, String timestampColumn, String extraCondition) {
		this.table = table;
		this.idColumn = idColumn;
		this.timestampColumn = timestampColumn;
		this.extraCondition = extraCondition;
	}

	public static StatsMetric parse(String value) {
		try {
			return valueOf(value == null ? "" : value.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException exception) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
	}

	public String table() {
		return table;
	}

	public String idColumn() {
		return idColumn;
	}

	public String timestampColumn() {
		return timestampColumn;
	}

	public String extraCondition() {
		return extraCondition;
	}
}
