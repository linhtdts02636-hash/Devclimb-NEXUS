package com.devclimb.comment;

// Request sửa nội dung comment (chỉ chủ comment được phép sửa).
public record UpdateCommentRequest(String content) {
}
