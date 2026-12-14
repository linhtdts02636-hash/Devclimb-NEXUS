package com.devclimb.admin;

import java.time.Clock;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.report.Report;
import com.devclimb.report.ReportRepository;
import com.devclimb.report.ReportStatus;
import com.devclimb.user.User;

// Quản trị viên xem báo cáo của người dùng và đóng chúng. Cảnh cáo hay khoá vẫn làm ở AdminModerationService.
@Service
public class AdminReportService {

	private static final int MAXIMUM_PAGE_SIZE = 100;
	private static final Set<String> STATUS_FILTERS = Set.of("ALL", "PENDING", "RESOLVED", "DISMISSED");
	private static final Set<String> TARGET_FILTERS = Set.of("ALL", "POST", "COMMUNITY", "USER");

	private final AuthenticationService authenticationService;
	private final ReportRepository reportRepository;
	private final Clock clock;

	@Autowired
	public AdminReportService(AuthenticationService authenticationService, ReportRepository reportRepository) {
		this(authenticationService, reportRepository, Clock.systemUTC());
	}

	AdminReportService(AuthenticationService authenticationService, ReportRepository reportRepository, Clock clock) {
		this.authenticationService = authenticationService;
		this.reportRepository = reportRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AdminPageDTO<AdminReportDTO> list(AuthenticatedFirebaseUser firebaseUser, String status, String targetType,
			int page, int size) {
		authenticationService.findCurrentAdmin(firebaseUser);
		String statusFilter = status == null ? "ALL" : status.toUpperCase();
		String targetFilter = targetType == null ? "ALL" : targetType.toUpperCase();
		if (!STATUS_FILTERS.contains(statusFilter) || !TARGET_FILTERS.contains(targetFilter)) {
			throw new ApiException(ErrorCode.REPORT_INVALID);
		}
		int safeSize = Math.min(Math.max(size, 1), MAXIMUM_PAGE_SIZE);
		return AdminPageDTO.of(reportRepository.search(statusFilter, targetFilter,
				PageRequest.of(Math.max(page, 0), safeSize)));
	}

	@Transactional(readOnly = true)
	public long countPending(AuthenticatedFirebaseUser firebaseUser) {
		authenticationService.findCurrentAdmin(firebaseUser);
		return reportRepository.countByStatus(ReportStatus.PENDING);
	}

	@Transactional
	public void changeStatus(AuthenticatedFirebaseUser firebaseUser, Integer reportId,
			AdminReportStatusRequest request) {
		User admin = authenticationService.findCurrentAdmin(firebaseUser);
		if (request == null || request.status() == null || request.status() == ReportStatus.PENDING) {
			throw new ApiException(ErrorCode.REPORT_STATUS_INVALID);
		}
		Report report = reportRepository.findByIdForUpdate(reportId)
				.orElseThrow(() -> new ApiException(ErrorCode.REPORT_NOT_FOUND));
		if (report.getStatus() != ReportStatus.PENDING) {
			throw new ApiException(ErrorCode.REPORT_ALREADY_CLOSED);
		}
		report.close(request.status(), admin.getId(), clock.instant());
	}
}
