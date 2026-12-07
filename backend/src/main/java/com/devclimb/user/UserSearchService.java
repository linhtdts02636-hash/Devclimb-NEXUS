package com.devclimb.user;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.common.util.LikePattern;

@Service
public class UserSearchService {

	private static final int MAXIMUM_RESULTS = 20;

	private final UserRepository userRepository;

	public UserSearchService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	// Chữ trống thì trả danh sách rỗng chứ không liệt kê toàn bộ người dùng.
	@Transactional(readOnly = true)
	public List<UserSearchResultDTO> search(String query, int size) {
		String pattern = LikePattern.containing(query);
		if (pattern == null) {
			return List.of();
		}
		// Mẫu "khớp đầu chuỗi" là mẫu chứa bỏ dấu % đầu tiên.
		String prefixPattern = pattern.substring(1);
		int safeSize = Math.min(Math.max(1, size), MAXIMUM_RESULTS);
		return userRepository.searchActiveByName(pattern, prefixPattern, PageRequest.of(0, safeSize)).stream()
				.map(UserSearchResultDTO::from)
				.toList();
	}
}
