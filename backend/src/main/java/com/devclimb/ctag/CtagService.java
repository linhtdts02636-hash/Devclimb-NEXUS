package com.devclimb.ctag;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;

@Service
public class CtagService {

	private static final int MAXIMUM_TAGS = 5;
	private static final int MAXIMUM_TAG_LENGTH = 50;

	private final CtagRepository ctagRepository;
	private final CtagCommunityRepository ctagCommunityRepository;
	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final AuthenticationService authenticationService;

	public CtagService(CtagRepository ctagRepository, CtagCommunityRepository ctagCommunityRepository,
			CommunityRepository communityRepository, UserCommunityRepository userCommunityRepository,
			AuthenticationService authenticationService) {
		this.ctagRepository = ctagRepository;
		this.ctagCommunityRepository = ctagCommunityRepository;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.authenticationService = authenticationService;
	}

	// Danh mục tag toàn hệ thống, sắp xếp theo số community đang dùng giảm dần.
	@Transactional(readOnly = true)
	public List<CtagDTO> listTags(String search) {
		return toDtos(ctagRepository.findTagUsage("%" + normalizeSearch(search) + "%"));
	}

	// Tag của một community; community riêng tư chỉ trả cho thành viên.
	@Transactional(readOnly = true)
	public List<CtagDTO> listCommunityTags(AuthenticatedFirebaseUser firebaseUser, String name) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireVisibleCommunity(name, user);
		return toDtos(ctagCommunityRepository.findUsageOfCommunity(community.getId()));
	}

	@Transactional
	public List<CtagDTO> updateCommunityTags(AuthenticatedFirebaseUser firebaseUser, String name,
			UpdateCommunityTagsRequest request) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireOwnedCommunity(name, user);
		return replaceTags(community, request.tags());
	}

	// Thay toàn bộ tag của community. Được gọi từ PATCH community để việc lưu
	// thông tin và tag nằm chung một transaction.
	@Transactional
	public List<CtagDTO> replaceTags(Community community, List<String> rawTags) {
		List<String> tagNames = normalizeTags(rawTags);
		ctagCommunityRepository.deleteByIdCommunityId(community.getId());

		if (!tagNames.isEmpty()) {
			// Upsert trước để hai community cùng tạo một tag mới không đụng unique constraint.
			for (String tagName : tagNames) {
				ctagRepository.insertIfAbsent(tagName);
			}
			List<Ctag> tags = ctagRepository.findByNameIn(tagNames);
			ctagCommunityRepository.saveAll(tags.stream()
					.map(tag -> new CtagCommunity(tag, community))
					.toList());
		}

		ctagCommunityRepository.flush();
		return toDtos(ctagCommunityRepository.findUsageOfCommunity(community.getId()));
	}

	private Community requireVisibleCommunity(String name, User user) {
		Community community = communityRepository.findByNameAndActiveTrue(name)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
		if (!community.isPublic() && findMembership(user, community).isEmpty()) {
			throw new ApiException(ErrorCode.COMMUNITY_NOT_FOUND);
		}
		return community;
	}

	private Community requireOwnedCommunity(String name, User user) {
		Community community = requireVisibleCommunity(name, user);
		boolean isOwner = findMembership(user, community).map(UserCommunity::isOwner).orElse(false);
		if (!isOwner) {
			throw new ApiException(ErrorCode.COMMUNITY_FORBIDDEN);
		}
		return community;
	}

	private Optional<UserCommunity> findMembership(User user, Community community) {
		return userCommunityRepository.findById(new UserCommunityId(user.getId(), community.getId()));
	}

	private List<String> normalizeTags(List<String> rawTags) {
		if (rawTags == null) {
			return List.of();
		}

		Set<String> normalized = new LinkedHashSet<>();
		for (String rawTag : rawTags) {
			String tag = normalizeTag(rawTag);
			if (tag.isEmpty()) {
				continue;
			}
			if (tag.length() > MAXIMUM_TAG_LENGTH) {
				throw new ApiException(ErrorCode.INVALID_REQUEST);
			}
			normalized.add(tag);
			if (normalized.size() > MAXIMUM_TAGS) {
				throw new ApiException(ErrorCode.INVALID_REQUEST);
			}
		}
		return List.copyOf(normalized);
	}

	private String normalizeTag(String rawTag) {
		if (rawTag == null) {
			return "";
		}
		return rawTag.trim()
				.toLowerCase(Locale.ROOT)
				.replaceAll("\\s+", "-")
				.replaceAll("-+", "-")
				.replaceAll("^-|-$", "");
	}

	private String normalizeSearch(String search) {
		if (search == null) {
			return "";
		}
		return normalizeTag(search);
	}

	private List<CtagDTO> toDtos(List<Object[]> rows) {
		return rows.stream()
				.map(row -> new CtagDTO(((Number) row[0]).intValue(), (String) row[1], ((Number) row[2]).longValue()))
				.toList();
	}
}
