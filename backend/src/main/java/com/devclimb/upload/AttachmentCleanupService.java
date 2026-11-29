package com.devclimb.upload;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.devclimb.common.config.R2Properties;

import software.amazon.awssdk.services.s3.S3Client;

// Xoá file trên R2 của các bài bị xoá. Dòng attachment tự mất theo bài nhờ ON DELETE CASCADE, nhưng file trên R2 thì không.
@Service
public class AttachmentCleanupService {

	private static final Logger LOGGER = LoggerFactory.getLogger(AttachmentCleanupService.class);

	private final AttachmentRepository attachmentRepository;
	private final S3Client s3Client;
	private final R2Properties r2Properties;

	public AttachmentCleanupService(AttachmentRepository attachmentRepository, S3Client s3Client,
			R2Properties r2Properties) {
		this.attachmentRepository = attachmentRepository;
		this.s3Client = s3Client;
		this.r2Properties = r2Properties;
	}

	// Phải gọi trước khi xoá bài: sau đó dòng attachment đã mất nên không còn biết file nào cần xoá.
	public void removeFilesOfPost(Integer postId) {
		removeAfterCommit(attachmentRepository.findUrlsByPostId(postId));
	}

	public void removeFilesOfCommunity(Integer communityId) {
		removeAfterCommit(attachmentRepository.findUrlsByCommunityId(communityId));
	}

	public void removeFilesOfAuthorInCommunity(Integer userId, Integer communityId) {
		removeAfterCommit(attachmentRepository.findUrlsByAuthorInCommunity(userId, communityId));
	}

	// Chỉ xoá file sau khi giao dịch xoá bài đã commit; nếu giao dịch bị huỷ thì bài còn và file phải còn.
	private void removeAfterCommit(List<String> urls) {
		if (urls.isEmpty()) {
			return;
		}
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			deleteObjects(urls);
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				deleteObjects(urls);
			}
		});
	}

	// Lỗi R2 chỉ được ghi log: bài đã xoá xong, không nên làm hỏng request chỉ vì không dọn được file.
	private void deleteObjects(List<String> urls) {
		String ownedPrefix = r2Properties.publicUrlOf(PostAttachmentUploadService.POST_ATTACHMENT_FOLDER);
		for (String url : urls) {
			if (url == null || !url.startsWith(ownedPrefix)) {
				continue;
			}
			String objectKey = url.substring(r2Properties.publicUrlOf("").length());
			try {
				s3Client.deleteObject(request -> request.bucket(r2Properties.bucket()).key(objectKey));
			} catch (RuntimeException exception) {
				LOGGER.warn("Could not delete R2 object {}", objectKey, exception);
			}
		}
	}
}
