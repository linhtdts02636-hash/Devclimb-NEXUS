package com.devclimb.post;

import java.util.List;

import com.devclimb.attachment.AttachmentRequest;

// attachments để null hoặc rỗng nghĩa là bài chỉ có chữ.
public record CreatePostRequest(String title, String content, List<AttachmentRequest> attachments) {
}
