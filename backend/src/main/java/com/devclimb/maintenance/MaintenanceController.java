package com.devclimb.maintenance;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
public class MaintenanceController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final MaintenanceService maintenanceService;

	public MaintenanceController(MaintenanceService maintenanceService) {
		this.maintenanceService = maintenanceService;
	}

	// Công khai (filter bỏ qua path này) để trang bảo trì hỏi được khi chưa đăng nhập.
	@GetMapping("/api/maintenance")
	public MaintenanceDTO status() {
		return new MaintenanceDTO(maintenanceService.isEnabled());
	}

	@PutMapping("/api/admin/maintenance")
	public MaintenanceDTO update(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestBody UpdateMaintenanceRequest request) {
		return maintenanceService.setEnabled(firebaseUser, request.enabled());
	}
}
