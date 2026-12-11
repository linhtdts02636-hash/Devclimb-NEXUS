package com.devclimb.upload;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.user.User;

import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@Service
public class ImageUploadService {

	public static final String COMMUNITY_IMAGE_FOLDER = "communities/";
	public static final String CONTEST_IMAGE_FOLDER = "contests/";
	public static final String ACHIEVEMENT_IMAGE_FOLDER = "achievements/";
	public static final String USER_AVATAR_FOLDER = "users/avatars/";
	public static final String USER_BANNER_FOLDER = "users/banners/";

	private static final Map<String, String> EXTENSION_BY_CONTENT_TYPE = Map.of(
			"image/jpeg", "jpg",
			"image/png", "png",
			"image/webp", "webp");
	private static final long MAXIMUM_IMAGE_BYTES = 2L * 1024 * 1024;
	private static final long MAXIMUM_BANNER_BYTES = 5L * 1024 * 1024;
	private static final Duration UPLOAD_LINK_LIFETIME = Duration.ofMinutes(5);

	private final S3Presigner presigner;
	private final R2Properties r2Properties;

	public ImageUploadService(S3Presigner presigner, R2Properties r2Properties) {
		this.presigner = presigner;
		this.r2Properties = r2Properties;
	}

	public ImageUploadDTO createImageUpload(User user, ImageUploadRequest request) {
		ImageUploadRequest.Purpose purpose = request.purpose();
		if (purpose == null) {
			throw new ApiException(ErrorCode.UPLOAD_REJECTED);
		}
		return switch (purpose) {
			case IMAGE -> createUpload(COMMUNITY_IMAGE_FOLDER + user.getId() + "/", request, MAXIMUM_IMAGE_BYTES);
			case BANNER -> createUpload(COMMUNITY_IMAGE_FOLDER + user.getId() + "/", request, MAXIMUM_BANNER_BYTES);
			case CONTEST_BANNER -> createUpload(CONTEST_IMAGE_FOLDER + user.getId() + "/", request, MAXIMUM_BANNER_BYTES);
			case ACHIEVEMENT_IMAGE -> createUpload(achievementImageFolder(user.getId()), request, MAXIMUM_IMAGE_BYTES);
			case AVATAR -> createUpload(userAvatarFolder(user.getId()), request, MAXIMUM_IMAGE_BYTES);
			case USER_BANNER -> createUpload(userBannerFolder(user.getId()), request, MAXIMUM_BANNER_BYTES);
		};
	}

	private ImageUploadDTO createUpload(String folder, ImageUploadRequest request, long maximumBytes) {
		String extension = request.contentType() == null ? null : EXTENSION_BY_CONTENT_TYPE.get(request.contentType());
		if (extension == null || request.size() <= 0 || request.size() > maximumBytes) {
			throw new ApiException(ErrorCode.UPLOAD_REJECTED);
		}

		String objectKey = folder + UUID.randomUUID() + "." + extension;
		return new ImageUploadDTO(createUploadLink(objectKey, request.contentType(), request.size()),
				r2Properties.publicUrlOf(objectKey));
	}

	// Link PUT có chữ ký, chỉ dùng được cho đúng object key, content type và dung lượng đã khai báo.
	public String createUploadLink(String objectKey, String contentType, long size) {
		PutObjectRequest putRequest = PutObjectRequest.builder()
				.bucket(r2Properties.bucket())
				.key(objectKey)
				.contentType(contentType)
				.contentLength(size)
				.build();
		return presigner.presignPutObject(PutObjectPresignRequest.builder()
				.signatureDuration(UPLOAD_LINK_LIFETIME)
				.putObjectRequest(putRequest)
				.build()).url().toString();
	}

	public static String userAvatarFolder(Integer userId) {
		return USER_AVATAR_FOLDER + userId + "/";
	}

	public static String userBannerFolder(Integer userId) {
		return USER_BANNER_FOLDER + userId + "/";
	}

	public static String achievementImageFolder(Integer userId) {
		return ACHIEVEMENT_IMAGE_FOLDER + userId + "/";
	}

	// Chỉ nhận URL do chính DevClimb cấp trong thư mục tương ứng, tránh lưu ảnh từ nguồn ngoài.
	public String requireOwnedUrl(String url, String folder) {
		if (url == null || url.isBlank()) {
			return null;
		}
		if (!url.startsWith(r2Properties.publicUrlOf(folder))) {
			throw new ApiException(ErrorCode.IMAGE_URL_INVALID);
		}
		return url;
	}
}
