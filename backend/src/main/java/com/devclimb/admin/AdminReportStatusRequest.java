package com.devclimb.admin;

import com.devclimb.report.ReportStatus;

// Chỉ nhận RESOLVED hoặc DISMISSED.
public record AdminReportStatusRequest(ReportStatus status) {
}
