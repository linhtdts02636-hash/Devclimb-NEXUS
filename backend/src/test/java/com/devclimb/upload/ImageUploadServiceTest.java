package com.devclimb.upload;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.user.User;

import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của ảnh tải lên dịch vụ bằng JUnit 5 và Mockito.
class ImageUploadServiceTest {

	@Mock
	private S3Presigner presigner;

	private ImageUploadService imageUploadService;
	private User uploader;

	@BeforeEach
	void setUp() {
		R2Properties r2Properties = new R2Properties("acc", "key", "secret", "bucket", "https://cdn.example.com");
		imageUploadService = new ImageUploadService(presigner, r2Properties);
		uploader = user(12);
	}

	private void stubPresignedUrl(String url) throws Exception {
		PresignedPutObjectRequest presigned = mock(PresignedPutObjectRequest.class);
		when(presigned.url()).thenReturn(URI.create(url).toURL());
		when(presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(presigned);
	}

	// Tình huống: tạo ảnh tải lên routes each mục đích đến its thư mục. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void createImageUpload_routesEachPurposeToItsFolder() throws Exception {
		stubPresignedUrl("https://r2.example.com/signed");

		ImageUploadDTO communityImage = imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.IMAGE, "image/png", 1024));
		ImageUploadDTO communityBanner = imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.BANNER, "image/webp", 4L * 1024 * 1024));
		ImageUploadDTO contestBanner = imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.CONTEST_BANNER, "image/jpeg", 3L * 1024 * 1024));
		ImageUploadDTO avatar = imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.AVATAR, "image/jpeg", 512));
		ImageUploadDTO userBanner = imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.USER_BANNER, "image/png", 3L * 1024 * 1024));

		assertThat(communityImage.publicUrl()).startsWith("https://cdn.example.com/communities/12/").endsWith(".png");
		assertThat(communityBanner.publicUrl()).startsWith("https://cdn.example.com/communities/12/").endsWith(".webp");
		assertThat(contestBanner.publicUrl()).startsWith("https://cdn.example.com/contests/12/").endsWith(".jpg");
		assertThat(avatar.publicUrl()).startsWith("https://cdn.example.com/users/avatars/12/").endsWith(".jpg");
		assertThat(userBanner.publicUrl()).startsWith("https://cdn.example.com/users/banners/12/").endsWith(".png");
	}

	// Tình huống: tạo ảnh tải lên từ chối không hợp lệ mục đích loại nội dung và kích thước. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void createImageUpload_rejectsInvalidPurposeContentTypeAndSize() {
		assertErrorCode(() -> imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(null, "image/png", 1024)), ErrorCode.UPLOAD_REJECTED);

		assertErrorCode(() -> imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.IMAGE, "image/svg+xml", 1024)),
				ErrorCode.UPLOAD_REJECTED);

		assertErrorCode(() -> imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.IMAGE, "image/png", 0)),
				ErrorCode.UPLOAD_REJECTED);

		// IMAGE giới hạn 2 MB, BANNER giới hạn 5 MB.
		assertErrorCode(() -> imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.IMAGE, "image/png", 2L * 1024 * 1024 + 1)),
				ErrorCode.UPLOAD_REJECTED);

		assertErrorCode(() -> imageUploadService.createImageUpload(uploader,
				new ImageUploadRequest(ImageUploadRequest.Purpose.USER_BANNER, "image/png", 5L * 1024 * 1024 + 1)),
				ErrorCode.UPLOAD_REJECTED);
	}

	// Tình huống: require thuộc sở hữu URL xác thực prefix và allows rỗng. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void requireOwnedUrl_validatesPrefixAndAllowsBlank() {
		assertThat(imageUploadService.requireOwnedUrl(null, ImageUploadService.userAvatarFolder(12))).isNull();
		assertThat(imageUploadService.requireOwnedUrl("   ", ImageUploadService.userAvatarFolder(12))).isNull();

		String owned = "https://cdn.example.com/users/avatars/12/abc.png";
		assertThat(imageUploadService.requireOwnedUrl(owned, ImageUploadService.userAvatarFolder(12)))
				.isEqualTo(owned);

		assertErrorCode(() -> imageUploadService.requireOwnedUrl("https://evil.example.com/a.png",
				ImageUploadService.userAvatarFolder(12)), ErrorCode.IMAGE_URL_INVALID);
	}
}
