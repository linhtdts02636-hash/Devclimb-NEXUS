package com.devclimb.upload;

// url là link công khai do API upload trả về; name và size chỉ để hiển thị.
public record AttachmentRequest(String url, String name, long size) {
}
