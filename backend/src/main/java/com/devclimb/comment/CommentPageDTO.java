package com.devclimb.comment;

import java.util.List;

// Response phân trang cursor cho danh sách comment/reply.
// totalCount: tổng số item trong phạm vi danh sách (vd: tổng replies của 1 comment gốc). Có thể null nếu không áp dụng.
public record CommentPageDTO(List<CommentDTO> items, Integer nextCursor, Integer totalCount) {
}
