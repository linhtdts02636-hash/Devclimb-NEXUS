package com.devclimb.upload;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của bài viết tệp đính kèm tải lên dịch vụ bằng JUnit 5 và Mockito.
class PostAttachmentUploadServiceTest {

	private static final int USER_ID = 1;
	private static final int COMMUNITY_ID = 10;
	private static final String PUBLIC_BASE_URL = "https://cdn.example.com";
	private static final long ONE_MEGABYTE = 1024L * 1024;

	@Mock
	private ImageUploadService imageUploadService;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private S3Client s3Client;

	private PostAttachmentUploadService uploadService;

	@BeforeEach
	void setUp() {
		R2Properties r2Properties = new R2Properties("account", "key", "secret", "bucket", PUBLIC_BASE_URL);
		uploadService = new PostAttachmentUploadService(imageUploadService, communityAccessService,
				userCommunityRepository, r2Properties, s3Client);
	}

	private void givenActiveMember() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(USER_ID, COMMUNITY_ID))
				.thenReturn(true);
	}

	private void givenPresignedLink() {
		when(imageUploadService.createUploadLink(anyString(), anyString(), anyLong())).thenReturn("https://upload.example.com/put");
	}

	private PostAttachmentUploadRequest request(String fileName, long size) {
		return new PostAttachmentUploadRequest(COMMUNITY_ID, fileName, "ignored/by-server", size);
	}

	// Tình huống: thành viên có thể tải lên an ảnh không có attach các tệp quyền. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void memberCanUploadAnImageWithoutAttachFilesPermission() {
		givenActiveMember();
		givenPresignedLink();

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID), request("photo.png", ONE_MEGABYTE));

		assertThat(result.contentType()).isEqualTo("image/png");
		assertThat(result.uploadUrl()).isEqualTo("https://upload.example.com/put");
		assertThat(result.publicUrl()).startsWith(PUBLIC_BASE_URL + "/posts/" + USER_ID + "/").endsWith(".png");
		verifyNoInteractions(communityAccessService);
	}

	// Tình huống: ảnh phần mở rộng là matched ignoring case. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void imageExtensionIsMatchedIgnoringCase() {
		givenActiveMember();
		givenPresignedLink();

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID), request("PHOTO.JPG", ONE_MEGABYTE));

		assertThat(result.contentType()).isEqualTo("image/jpeg");
	}

	// Tình huống: ảnh larger hơn năm megabyte bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void imageLargerThanFiveMegabytesIsRejected() {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID),
				request("big.png", PostAttachmentUploadService.MAXIMUM_IMAGE_BYTES + 1)), ErrorCode.ATTACHMENT_REJECTED);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	// Tình huống: ảnh của exactly năm megabyte được chấp nhận. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void imageOfExactlyFiveMegabytesIsAccepted() {
		givenActiveMember();
		givenPresignedLink();

		uploadService.createUpload(user(USER_ID), request("max.webp", PostAttachmentUploadService.MAXIMUM_IMAGE_BYTES));

		verify(imageUploadService).createUploadLink(anyString(), eq("image/webp"),
				eq(PostAttachmentUploadService.MAXIMUM_IMAGE_BYTES));
	}

	// Tình huống: tệp tải lên requires attach các tệp quyền. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void fileUploadRequiresAttachFilesPermission() {
		givenActiveMember();
		givenPresignedLink();

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID), request("notes.pdf", 2 * ONE_MEGABYTE));

		verify(communityAccessService).requirePermission(USER_ID, COMMUNITY_ID, CommunityPermission.ATTACH_FILES);
		assertThat(result.contentType()).isEqualTo("application/pdf");
		assertThat(result.publicUrl()).endsWith(".pdf");
	}

	// Tình huống: thành viên không có attach các tệp quyền không thể tải lên afile. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void memberWithoutAttachFilesPermissionCannotUploadAFile() {
		givenActiveMember();
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService).requirePermission(USER_ID,
				COMMUNITY_ID, CommunityPermission.ATTACH_FILES);

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request("notes.pdf", ONE_MEGABYTE)),
				ErrorCode.PERMISSION_DENIED);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	// Tình huống: tệp larger hơn hai mươi megabyte bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void fileLargerThanTwentyMegabytesIsRejected() {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID),
				request("archive.zip", PostAttachmentUploadService.MAXIMUM_FILE_BYTES + 1)),
				ErrorCode.ATTACHMENT_REJECTED);
	}

	// Tình huống: tệp trong khoảng năm và hai mươi megabyte được chấp nhận. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void fileBetweenFiveAndTwentyMegabytesIsAccepted() {
		givenActiveMember();
		givenPresignedLink();

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID),
				request("archive.zip", 15 * ONE_MEGABYTE));

		assertThat(result.contentType()).isEqualTo("application/zip");
	}

	// Tình huống: rỗng hoặc âm kích thước bị từ chối. Thiết lập: truyền bộ tham số đầu vào được khai báo cho test rồi thiết lập mock/dữ liệu. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@ParameterizedTest
	@ValueSource(longs = { 0, -1 })
	void emptyOrNegativeSizeIsRejected(long size) {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request("photo.png", size)),
				ErrorCode.ATTACHMENT_REJECTED);
	}

	// Tình huống: bị chặn hoặc thiếu phần mở rộng bị từ chối. Thiết lập: truyền bộ tham số đầu vào được khai báo cho test rồi thiết lập mock/dữ liệu. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@ParameterizedTest
	@ValueSource(strings = { "setup.exe", "run.sh", "page.html", "vector.svg", "script.bat", "README", "photo.png.exe",
			"archive.", "", "   " })
	void blockedOrMissingExtensionsAreRejected(String fileName) {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request(fileName, ONE_MEGABYTE)),
				ErrorCode.ATTACHMENT_REJECTED);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	// Tình huống: thiếu tên tệp bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void missingFileNameIsRejected() {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request(null, ONE_MEGABYTE)),
				ErrorCode.ATTACHMENT_REJECTED);
	}

	// Tình huống: máy chủ chọn loại nội dung từ phần mở rộng và bỏ qua giá trị loại nội dung do client gửi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void serverChoosesContentTypeFromExtensionAndIgnoresWhatTheClientSent() {
		givenActiveMember();
		givenPresignedLink();
		PostAttachmentUploadRequest request = new PostAttachmentUploadRequest(COMMUNITY_ID, "Main.java", "text/html",
				1000);

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID), request);

		assertThat(result.contentType()).isEqualTo("text/plain");
		verify(imageUploadService).createUploadLink(anyString(), eq("text/plain"), eq(1000L));
	}

	// Tình huống: không thành viên không thể tải lên. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void nonMemberCannotUpload() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(USER_ID, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request("photo.png", ONE_MEGABYTE)),
				ErrorCode.NOT_A_MEMBER);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	// Tình huống: yêu cầu không có cộng đồng bị từ chối. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void requestWithoutCommunityIsRejected() {
		PostAttachmentUploadRequest request = new PostAttachmentUploadRequest(null, "photo.png", "image/png", 10);

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), null), ErrorCode.INVALID_REQUEST);
	}

	// Tình huống: của mình uploaded URL được nhận diện. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void ownUploadedUrlIsRecognised() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc.png")).isTrue();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc.pdf")).isTrue();
	}

	// Tình huống: URL từ khác người dùng thư mục là không được chấp nhận. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void urlFromAnotherUsersFolderIsNotAccepted() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/2/abc.png")).isFalse();
		// "posts/10/" bắt đầu bằng "posts/1" nhưng không phải thư mục của người dùng 1.
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/10/abc.png")).isFalse();
	}

	// Tình huống: nước ngoài máy chủ hoặc other thư mục là không được chấp nhận. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void foreignHostOrOtherFolderIsNotAccepted() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, "https://evil.example.com/posts/1/abc.png")).isFalse();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/communities/1/abc.png")).isFalse();
	}

	// Tình huống: URL có bị chặn hoặc thiếu phần mở rộng hoặc null là không được chấp nhận. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void urlWithBlockedOrMissingExtensionOrNullIsNotAccepted() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc.exe")).isFalse();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc")).isFalse();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, null)).isFalse();
	}

	// Tình huống: uploaded object là looked up trong the bucket bằng its key. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void uploadedObjectIsLookedUpInTheBucketByItsKey() {
		uploadService.requireUploadedObject(PUBLIC_BASE_URL + "/posts/1/abc.png");

		ArgumentCaptor<Consumer<HeadObjectRequest.Builder>> captured = ArgumentCaptor.forClass(Consumer.class);
		verify(s3Client).headObject(captured.capture());
		HeadObjectRequest.Builder builder = HeadObjectRequest.builder();
		captured.getValue().accept(builder);
		HeadObjectRequest request = builder.build();
		assertThat(request.bucket()).isEqualTo("bucket");
		assertThat(request.key()).isEqualTo("posts/1/abc.png");
	}

	// Tình huống: URL của an object that không thực hiện exist bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void urlOfAnObjectThatDoesNotExistIsRejected() {
		doThrow(NoSuchKeyException.builder().build()).when(s3Client).headObject(ArgumentMatchers.<Consumer<HeadObjectRequest.Builder>>any());

		assertErrorCode(() -> uploadService.requireUploadedObject(PUBLIC_BASE_URL + "/posts/1/fake.png"),
				ErrorCode.ATTACHMENT_INVALID);
	}

	// Tình huống: other storage failures là không reported as an không hợp lệ link. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void otherStorageFailuresAreNotReportedAsAnInvalidLink() {
		doThrow(S3Exception.builder().statusCode(500).build()).when(s3Client)
				.headObject(ArgumentMatchers.<Consumer<HeadObjectRequest.Builder>>any());

		assertThatThrownBy(() -> uploadService.requireUploadedObject(PUBLIC_BASE_URL + "/posts/1/abc.png"))
				.isInstanceOf(S3Exception.class);
	}

	// Tình huống: loại là derived từ the URL phần mở rộng. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void typeIsDerivedFromTheUrlExtension() {
		assertThat(uploadService.typeOfUploadedUrl(PUBLIC_BASE_URL + "/posts/1/a.png")).isEqualTo(AttachmentType.IMAGE);
		assertThat(uploadService.typeOfUploadedUrl(PUBLIC_BASE_URL + "/posts/1/a.GIF")).isEqualTo(AttachmentType.IMAGE);
		assertThat(uploadService.typeOfUploadedUrl(PUBLIC_BASE_URL + "/posts/1/a.pdf")).isEqualTo(AttachmentType.FILE);
	}
}
