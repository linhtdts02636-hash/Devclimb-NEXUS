package com.devclimb.comment;

import com.devclimb.upload.AttachmentRequest;

// Request tạo comment/reply cho bài post cộng đồng.
// - parentId = null  -> comment cấp 1 dưới post gốc
// - parentId != null -> reply cho một comment khác trong cùng cây comment của post
public record CreateCommentRequest(String content, Integer parentId) {
}
