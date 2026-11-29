package com.devclimb.community;

import java.time.Instant;
import java.util.List;

import com.devclimb.role.CommunityPermission;

// Phần chung của cộng đồng; quan hệ của người xem nằm riêng trong membership (UserCommunityDTO).
// maxWarns là giới hạn cảnh cáo trước khi bị ban.
public record CommunityDTO(
		Integer id,
		String name,
		String imageUrl,
		String bannerUrl,
		String shoutout,
		boolean isPublic,
		long memberCount,
		Instant createdAt,
		int maxWarns,
		UserCommunityDTO membership) {

	// Dùng cho các biểu thức constructor JPQL trong CommunityRepository, vốn không tạo được record lồng nhau.
	public CommunityDTO(Integer id, String name, String imageUrl, String bannerUrl, String shoutout, boolean isPublic,
			long memberCount, boolean isMember, boolean isOwner, Instant createdAt, boolean isBanned, int maxWarns) {
		this(id, name, imageUrl, bannerUrl, shoutout, isPublic, memberCount, createdAt, maxWarns,
				new UserCommunityDTO(isMember, isOwner, isBanned, List.of()));
	}

	public static CommunityDTO of(Community community, long memberCount, boolean isMember, boolean isOwner) {
		return new CommunityDTO(community.getId(), community.getName(), community.getImageUrl(),
				community.getBannerUrl(), community.getShoutout(), community.isPublic(), memberCount,
				community.getCreatedAt(), community.getMaxWarns(), UserCommunityDTO.of(isMember, isOwner));
	}

	public CommunityDTO withPermissions(List<String> permissions) {
		return new CommunityDTO(id, name, imageUrl, bannerUrl, shoutout, isPublic, memberCount, createdAt, maxWarns,
				membership.withPermissions(permissions));
	}

	public CommunityDTO withAllPermissions() {
		return withPermissions(CommunityPermission.namesOf(List.of(CommunityPermission.values())));
	}
}
