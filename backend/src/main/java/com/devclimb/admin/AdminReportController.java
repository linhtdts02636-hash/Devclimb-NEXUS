package com.devclimb.admin;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final AdminReportService reportService;

	public AdminReportController(AdminReportService reportService) {
		this.reportService = reportService;
	}

	@GetMapping
	public AdminPageDTO<AdminReportDTO> list(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(defaultValue = "ALL") String status, @RequestParam(defaultValue = "ALL") String targetType,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return reportService.list(firebaseUser, status, targetType, page, size);
	}

	@GetMapping("/pending-count")
	public long countPending(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return reportService.countPending(firebaseUser);
	}

	@PatchMapping("/{reportId}/status")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changeStatus(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer reportId, @RequestBody AdminReportStatusRequest request) {
		reportService.changeStatus(firebaseUser, reportId, request);
	}
}
