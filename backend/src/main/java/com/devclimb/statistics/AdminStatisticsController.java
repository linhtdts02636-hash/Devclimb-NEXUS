package com.devclimb.statistics;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

// Endpoint chỉ đọc cho dashboard thống kê.
// Filter Firebase đã xác thực token và gắn AuthenticatedFirebaseUser; service kiểm tra quyền admin.
@RestController
@RequestMapping("/api/admin")
public class AdminStatisticsController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final AdminStatisticsService adminStatisticsService;

	public AdminStatisticsController(AdminStatisticsService adminStatisticsService) {
		this.adminStatisticsService = adminStatisticsService;
	}

	// GET /api/admin/statistics?from=yyyy-MM-dd&to=yyyy-MM-dd
	@GetMapping("/statistics")
	public AdminStatisticsDTO getStatistics(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to) {
		return adminStatisticsService.getStatistics(firebaseUser, from, to);
	}
}
