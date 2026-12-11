package com.devclimb.upload;

// contentType do server chọn theo đuôi file; client phải gửi đúng giá trị này trong header Content-Type khi PUT.
public record PostAttachmentUploadDTO(String uploadUrl, String publicUrl, String contentType) {
}
