package com.devclimb.home;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

// Cung cấp API đề xuất trang Home và dữ liệu thanh bên phải.
@RestController
@RequestMapping("/api/home")
public class HomeController {

	private final HomeService homeService;

	public HomeController(HomeService homeService) {
		this.homeService = homeService;
	}

	// Dùng POST thay vì GET vì danh sách seen*Ids từ frontend cache có thể lên tới 1000 id, vượt giới hạn URL.
	@PostMapping("/feed")
	public HomeFeedResponse getFeed(
			@RequestBody(required = false) HomeFeedRequest request,
			@RequestAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) AuthenticatedFirebaseUser firebaseUser) {
		HomeFeedRequest safeRequest = request != null
				? request
				: new HomeFeedRequest(null, null, null, null, null, false);
		return homeService.getFeed(firebaseUser, safeRequest);
	}

	@GetMapping("/sidebar")
	public HomeSidebarResponse getSidebar() {
		return homeService.getSidebar();
	}
}
