package com.devclimb.home;

import java.util.List;

// nextCursor là id bài cuối của trang này, gửi lại làm "before" để lấy trang kế tiếp; null nghĩa là đã hết kết quả.
public record PostSearchResponse(List<HomePostItemDTO> posts, Integer nextCursor) {
}
