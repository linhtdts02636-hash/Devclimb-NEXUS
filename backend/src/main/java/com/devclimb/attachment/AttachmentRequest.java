package com.devclimb.attachment;

// url là link công khai do API upload trả về; name, size và contentType chỉ để hiển thị.
public record AttachmentRequest(String url, String name, long size, String contentType) {
}
