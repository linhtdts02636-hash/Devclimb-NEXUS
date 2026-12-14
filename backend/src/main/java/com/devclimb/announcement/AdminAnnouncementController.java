package com.devclimb.announcement;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

// Endpoint ghi chỉ dành cho platform admin; filter Firebase vẫn bắt buộc token với các method này.
@RestController
@RequestMapping("/api/announcements")
public class AdminAnnouncementController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final AnnouncementService announcementService;

	public AdminAnnouncementController(AnnouncementService announcementService) {
		this.announcementService = announcementService;
	}

	// Admin xem cả bản nháp; path này không khớp pattern GET công khai nên filter vẫn bắt buộc token.
	@GetMapping("/manage")
	public AnnouncementPageDTO manage(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size) {
		return announcementService.listForAdmin(firebaseUser, page, size);
	}

	@GetMapping("/manage/{id}")
	public AnnouncementDTO manageDetail(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer id) {
		return announcementService.getForAdmin(firebaseUser, id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public AnnouncementDTO create(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestBody CreateAnnouncementRequest request) {
		return announcementService.create(firebaseUser, request);
	}

	@PutMapping("/{id}")
	public AnnouncementDTO update(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer id, @RequestBody UpdateAnnouncementRequest request) {
		return announcementService.update(firebaseUser, id, request);
	}

	@PatchMapping("/{id}/pin")
	public AnnouncementDTO pin(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer id) {
		return announcementService.pin(firebaseUser, id);
	}

	@PatchMapping("/{id}/unpin")
	public AnnouncementDTO unpin(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer id) {
		return announcementService.unpin(firebaseUser, id);
	}

	// Xóa cứng khỏi DB; service kiểm tra quyền admin và trả id tb cũ hơn liền kề (nếu có).
	@DeleteMapping("/{id}")
	public AnnouncementDeleteResult delete(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer id) {
		return announcementService.delete(firebaseUser, id);
	}
}
