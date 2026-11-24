package com.devclimb.attachment;

public record AttachmentDTO(String url, String name, Long size, String contentType) {

	public static AttachmentDTO of(Attachment attachment) {
		return new AttachmentDTO(attachment.getUrl(), attachment.getName(), attachment.getSize(),
				attachment.getContentType());
	}
}
