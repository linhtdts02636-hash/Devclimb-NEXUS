package com.devclimb.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.devclimb.common.config.R2Properties;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của dọn dẹp tệp đính kèm dịch vụ bằng JUnit 5 và Mockito.
class AttachmentCleanupServiceTest {

	private static final String PUBLIC_BASE_URL = "https://cdn.example.com";

	@Mock
	private AttachmentRepository attachmentRepository;
	@Mock
	private S3Client s3Client;

	private AttachmentCleanupService cleanupService;

	@BeforeEach
	void setUp() {
		R2Properties r2Properties = new R2Properties("account", "key", "secret", "bucket", PUBLIC_BASE_URL);
		cleanupService = new AttachmentCleanupService(attachmentRepository, s3Client, r2Properties);
	}

	@AfterEach
	void clearTransactionSynchronization() {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.clearSynchronization();
		}
	}

	private List<String> deletedKeys(int expectedCalls) {
		ArgumentCaptor<Consumer<DeleteObjectRequest.Builder>> captured = ArgumentCaptor.forClass(Consumer.class);
		verify(s3Client, times(expectedCalls)).deleteObject(captured.capture());
		return captured.getAllValues().stream().map(consumer -> {
			DeleteObjectRequest.Builder builder = DeleteObjectRequest.builder();
			consumer.accept(builder);
			DeleteObjectRequest request = builder.build();
			assertThat(request.bucket()).isEqualTo("bucket");
			return request.key();
		}).toList();
	}

	// Tình huống: các tệp của apost là đã xoá từ the bucket bằng their keys. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void filesOfAPostAreDeletedFromTheBucketByTheirKeys() {
		when(attachmentRepository.findUrlsByPostId(5))
				.thenReturn(List.of(PUBLIC_BASE_URL + "/posts/1/a.png", PUBLIC_BASE_URL + "/posts/1/b.pdf"));

		cleanupService.removeFilesOfPost(5);

		assertThat(deletedKeys(2)).containsExactly("posts/1/a.png", "posts/1/b.pdf");
	}

	// Tình huống: các tệp của an tác giả trong acommunity là đã xoá. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void filesOfAnAuthorInACommunityAreDeleted() {
		when(attachmentRepository.findUrlsByAuthorInCommunity(1, 10))
				.thenReturn(List.of(PUBLIC_BASE_URL + "/posts/1/a.png"));

		cleanupService.removeFilesOfAuthorInCommunity(1, 10);

		assertThat(deletedKeys(1)).containsExactly("posts/1/a.png");
	}

	// Tình huống: các tệp của awhole cộng đồng là đã xoá. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void filesOfAWholeCommunityAreDeleted() {
		when(attachmentRepository.findUrlsByCommunityId(10))
				.thenReturn(List.of(PUBLIC_BASE_URL + "/posts/1/a.png", PUBLIC_BASE_URL + "/posts/2/b.pdf"));

		cleanupService.removeFilesOfCommunity(10);

		assertThat(deletedKeys(2)).containsExactly("posts/1/a.png", "posts/2/b.pdf");
	}

	// Tình huống: bài viết không có các tệp không thực hiện touch the bucket. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void postWithoutFilesDoesNotTouchTheBucket() {
		when(attachmentRepository.findUrlsByPostId(5)).thenReturn(List.of());

		cleanupService.removeFilesOfPost(5);

		verifyNoInteractions(s3Client);
	}

	// Tình huống: các URL bên ngoài the bài viết thư mục là never đã xoá. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void urlsOutsideThePostFolderAreNeverDeleted() {
		when(attachmentRepository.findUrlsByPostId(5)).thenReturn(List.of(
				PUBLIC_BASE_URL + "/communities/1/banner.png",
				"https://evil.example.com/posts/1/a.png",
				PUBLIC_BASE_URL + "/posts/1/ok.png"));

		cleanupService.removeFilesOfPost(5);

		assertThat(deletedKeys(1)).containsExactly("posts/1/ok.png");
	}

	// Tình huống: các tệp là chỉ đã xoá sau the giao dịch commit. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void filesAreOnlyDeletedAfterTheTransactionCommits() {
		TransactionSynchronizationManager.initSynchronization();
		when(attachmentRepository.findUrlsByPostId(5)).thenReturn(List.of(PUBLIC_BASE_URL + "/posts/1/a.png"));

		cleanupService.removeFilesOfPost(5);

		verify(s3Client, never()).deleteObject(ArgumentMatchers.<Consumer<DeleteObjectRequest.Builder>>any());
		for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
			synchronization.afterCommit();
		}
		assertThat(deletedKeys(1)).containsExactly("posts/1/a.png");
	}

	// Tình huống: thất bại trên một tệp không thực hiện dừng the các tệp còn lại hoặc ném. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void failureOnOneFileDoesNotStopTheOthersOrThrow() {
		when(attachmentRepository.findUrlsByPostId(5))
				.thenReturn(List.of(PUBLIC_BASE_URL + "/posts/1/a.png", PUBLIC_BASE_URL + "/posts/1/b.png"));
		when(s3Client.deleteObject(ArgumentMatchers.<Consumer<DeleteObjectRequest.Builder>>any()))
				.thenThrow(S3Exception.builder().statusCode(500).build()).thenReturn(null);

		cleanupService.removeFilesOfPost(5);

		verify(s3Client, times(2)).deleteObject(any(Consumer.class));
	}
}
