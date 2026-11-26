package com.devclimb.moderation;

import java.util.List;

// Thành viên đang có nhiều cảnh cáo còn hiệu lực hơn giới hạn mới, kèm từng cảnh cáo để chủ chọn gỡ.
public record OverLimitMemberDTO(Integer userId, String name, String imageUrl, List<ActiveWarnDTO> warnings) {
}
