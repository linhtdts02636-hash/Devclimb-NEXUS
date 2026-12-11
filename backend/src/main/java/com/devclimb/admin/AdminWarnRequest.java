package com.devclimb.admin;

// type và durationDays được phép null để dùng giá trị mặc định (OTHER_VIOLATIONS, 90 ngày).
public record AdminWarnRequest(ViolationType type, String content, Integer durationDays) {
}
