package com.devclimb.community;

import java.time.Instant;
import java.util.List;

import com.devclimb.role.CommunityPermission;

// permissions là quyền của chính người xem, chỉ được điền khi tra cứu một cộng đồng; các API danh sách để trống.
// isBanned là trạng thái của chính người xem; maxWarns là giới hạn cảnh cáo trước khi bị ban.
public record CommunityDTO(
		Integer id,
		String name,
		String imageUrl,
		String bannerUrl,
		String shoutout,
		boolean isPublic,
		long memberCount,
		boolean isMember,
		boolean isOwner,
		Instant createdAt,
		boolean isBanned,
		int maxWarns,
		List<String> permissions) {

	// Dùng cho các biểu thức constructor JPQL trong CommunityRepository, vốn không nạp được permissions.
	public CommunityDTO(Integer id, String name, String imageUrl, String bannerUrl, String shoutout, boolean isPublic,
			long memberCount, boolean isMember, boolean isOwner, Instant createdAt, boolean isBanned, int maxWarns) {
		this(id, name, imageUrl, bannerUrl, shoutout, isPublic, memberCount, isMember, isOwner, createdAt, isBanned,
				maxWarns, List.of());
	}

	public static CommunityDTO of(Community community, long memberCount, boolean isMember, boolean isOwner) {
		return new CommunityDTO(community.getId(), community.getName(), community.getImageUrl(),
				community.getBannerUrl(), community.getShoutout(), community.isPublic(), memberCount, isMember,
				isOwner, community.getCreatedAt(), false, community.getMaxWarns());
	}

	public CommunityDTO withPermissions(List<String> permissions) {
		return new CommunityDTO(id, name, imageUrl, bannerUrl, shoutout, isPublic, memberCount, isMember, isOwner,
				createdAt, isBanned, maxWarns, permissions);
	}

	public CommunityDTO withAllPermissions() {
		return withPermissions(CommunityPermission.namesOf(List.of(CommunityPermission.values())));
	}
}
