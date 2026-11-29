package com.devclimb.moderation;

import java.util.List;

// endedWarnIds là các cảnh cáo chủ chọn gỡ trước khi áp giới hạn mới; để null nghĩa là không gỡ cái nào.
public record ChangeMaxWarnsRequest(Integer maxWarns, List<Integer> endedWarnIds) {
}
