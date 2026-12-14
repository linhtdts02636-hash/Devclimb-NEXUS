package com.devclimb.admin;

import java.time.Instant;

import com.devclimb.report.ReportStatus;
import com.devclimb.report.ReportTargetType;

// postId là bài gốc cần mở (comment trỏ về bài cha), communityName dùng dựng link; cả hai null khi đối tượng đã bị xoá.
public record AdminReportDTO(Integer id, ReportTargetType targetType, ViolationType type, String description,
		ReportStatus status, Instant createdAt, String targetLabel, Integer communityId, Integer targetUserId,
		String reporterName, Integer postId, String communityName, Instant reviewedAt) {
}
