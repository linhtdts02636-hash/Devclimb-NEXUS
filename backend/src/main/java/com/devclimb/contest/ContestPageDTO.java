package com.devclimb.contest;

import java.util.List;

// Trang kết quả phân trang cho danh sách cuộc thi.
public record ContestPageDTO(List<ContestDTO> contests, boolean hasMore) {
}
