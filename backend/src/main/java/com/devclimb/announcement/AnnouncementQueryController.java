package com.devclimb.announcement;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Các endpoint đọc mở công khai cho cả khách chưa đăng nhập; filter Firebase bỏ qua đúng các GET này.
@RestController
@RequestMapping("/api/announcements")
public class AnnouncementQueryController {

	private final AnnouncementService announcementService;

	public AnnouncementQueryController(AnnouncementService announcementService) {
		this.announcementService = announcementService;
	}

	// GET /api/announcements?page=0&size=20
	@GetMapping
	public AnnouncementPageDTO list(
			@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size) {
		return announcementService.list(page, size);
	}

	// GET /api/announcements/ribbon
	@GetMapping("/ribbon")
	public List<AnnouncementRibbonDTO> ribbon() {
		return announcementService.ribbon();
	}

	// GET /api/announcements/{id}
	@GetMapping("/{id}")
	public AnnouncementDTO get(@PathVariable Integer id) {
		return announcementService.get(id);
	}
}
