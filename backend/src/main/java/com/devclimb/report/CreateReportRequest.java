package com.devclimb.report;

import com.devclimb.admin.ViolationType;

// description được phép null hoặc rỗng; tối đa 500 ký tự.
public record CreateReportRequest(ReportTargetType targetType, Integer targetId, ViolationType type,
		String description) {
}
