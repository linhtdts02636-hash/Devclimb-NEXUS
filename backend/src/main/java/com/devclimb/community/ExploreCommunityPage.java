package com.devclimb.community;

import java.util.List;

// total là số kết quả khớp bộ lọc (không phải số thẻ trong trang này) để giao diện hiện "N results".
public record ExploreCommunityPage(List<ExploreCommunityDTO> items, int page, int size, long total, boolean hasMore) {
}
