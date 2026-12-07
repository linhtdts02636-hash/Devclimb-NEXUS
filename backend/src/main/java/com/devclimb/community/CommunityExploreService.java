package com.devclimb.community;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.ctag.CtagCommunityRepository;
import com.devclimb.user.User;

@Service
public class CommunityExploreService {

	private static final Set<String> SORTS = Set.of("members", "newest", "name");
	private static final int MAXIMUM_QUERY_LENGTH = 100;
	private static final int MAXIMUM_FILTER_TAGS = 10;
	private static final int MAXIMUM_PAGE_SIZE = 50;

	private final CommunityRepository communityRepository;
	private final CtagCommunityRepository ctagCommunityRepository;
	private final AuthenticationService authenticationService;

	public CommunityExploreService(CommunityRepository communityRepository,
			CtagCommunityRepository ctagCommunityRepository, AuthenticationService authenticationService) {
		this.communityRepository = communityRepository;
		this.ctagCommunityRepository = ctagCommunityRepository;
		this.authenticationService = authenticationService;
	}

	@Transactional(readOnly = true)
	public ExploreCommunityPage explore(AuthenticatedFirebaseUser firebaseUser, String query, List<String> tags,
			String sort, int page, int size) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		if (!SORTS.contains(sort) || page < 0 || size < 1 || size > MAXIMUM_PAGE_SIZE) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		List<String> filterTags = normalizeFilterTags(tags);
		String pattern = toLikePattern(query);
		// Tham số danh sách không được rỗng; một chuỗi rỗng không khớp tag nào và tagCount = 0 nên không lọc gì.
		List<String> tagNames = filterTags.isEmpty() ? List.of("") : filterTags;

		long total = communityRepository.countExplore(user.getId(), pattern, tagNames, filterTags.size());
		// Lấy dư một dòng để biết còn trang sau mà không phụ thuộc vào total.
		List<Integer> ids = communityRepository.findExploreIds(user.getId(), pattern, tagNames, filterTags.size(), sort,
				size + 1, page * size);
		boolean hasMore = ids.size() > size;
		List<Integer> pageIds = hasMore ? ids.subList(0, size) : ids;
		if (pageIds.isEmpty()) {
			return new ExploreCommunityPage(List.of(), page, size, total, false);
		}

		Map<Integer, CommunityDTO> byId = communityRepository.findViewableByIds(pageIds, user.getId()).stream()
				.collect(Collectors.toMap(CommunityDTO::id, Function.identity()));
		Map<Integer, List<String>> tagsById = new HashMap<>();
		for (Object[] row : ctagCommunityRepository.findTagNamesOf(pageIds)) {
			tagsById.computeIfAbsent(((Number) row[0]).intValue(), key -> new ArrayList<>()).add((String) row[1]);
		}
		// findViewableByIds không giữ thứ tự nên dựng lại theo thứ tự của truy vấn sắp xếp.
		List<ExploreCommunityDTO> items = pageIds.stream()
				.map(byId::get)
				.filter(java.util.Objects::nonNull)
				.map(community -> ExploreCommunityDTO.of(community, tagsById.getOrDefault(community.id(), List.of())))
				.toList();
		return new ExploreCommunityPage(items, page, size, total, hasMore);
	}

	private List<String> normalizeFilterTags(List<String> tags) {
		if (tags == null) {
			return List.of();
		}
		Set<String> normalized = new LinkedHashSet<>();
		for (String tag : tags) {
			String cleaned = tag == null ? "" : tag.trim().toLowerCase(Locale.ROOT);
			if (!cleaned.isEmpty()) {
				normalized.add(cleaned);
			}
		}
		if (normalized.size() > MAXIMUM_FILTER_TAGS) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		return List.copyOf(normalized);
	}

	// Thoát ký tự đặc biệt của LIKE để người dùng gõ "%" hay "_" thì tìm đúng ký tự đó chứ không khớp mọi thứ.
	private String toLikePattern(String query) {
		String cleaned = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		if (cleaned.length() > MAXIMUM_QUERY_LENGTH) {
			cleaned = cleaned.substring(0, MAXIMUM_QUERY_LENGTH);
		}
		String escaped = cleaned.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
		return "%" + escaped + "%";
	}
}
