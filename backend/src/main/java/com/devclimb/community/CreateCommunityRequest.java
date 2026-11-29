package com.devclimb.community;

import java.util.List;

public record CreateCommunityRequest(String name, String shoutout, boolean isPublic, String imageUrl, String bannerUrl,
		List<String> tags) {
}
