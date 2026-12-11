package com.devclimb.admin;

// banned = true khi cảnh cáo này vượt ngưỡng và đối tượng bị khoá ngay.
public record AdminWarnResultDTO(Integer warnId, long activeWarns, int maxWarns, boolean banned) {
}
