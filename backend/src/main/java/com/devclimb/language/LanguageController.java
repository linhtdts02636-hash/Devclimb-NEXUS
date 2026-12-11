package com.devclimb.language;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Danh sách ngôn ngữ lập trình để ô tìm kiếm gợi ý cho lệnh lang:.
@RestController
@RequestMapping("/api/languages")
public class LanguageController {

	private final LanguageRepository languageRepository;

	public LanguageController(LanguageRepository languageRepository) {
		this.languageRepository = languageRepository;
	}

	@GetMapping
	public List<String> list() {
		return languageRepository.findAll().stream().map(Language::getName).sorted(String.CASE_INSENSITIVE_ORDER).toList();
	}
}
