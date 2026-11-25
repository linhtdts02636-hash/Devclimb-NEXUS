package com.devclimb.upload;

public record AttachmentDTO(String url, String name, Long size) {

	public static AttachmentDTO of(Attachment attachment) {
		return new AttachmentDTO(attachment.getUrl(), attachment.getName(), attachment.getSize());
	}
}
