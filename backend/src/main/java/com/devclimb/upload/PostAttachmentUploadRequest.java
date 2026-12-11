package com.devclimb.upload;

public record PostAttachmentUploadRequest(Integer communityId, String fileName, String contentType, long size) {
}
