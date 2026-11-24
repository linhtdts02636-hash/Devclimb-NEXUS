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
	public static final String PROFILE_AVATAR_FOLDER = "users/avatars/";
	public static final String PROFILE_BANNER_FOLDER = "users/banners/";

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

	public ImageUploadDTO createCommunityImageUpload(User user, ImageUploadRequest request) {
		ImageUploadRequest.Purpose purpose = request.purpose();
		if (purpose == null || (purpose != ImageUploadRequest.Purpose.IMAGE
				&& purpose != ImageUploadRequest.Purpose.BANNER
				&& purpose != ImageUploadRequest.Purpose.CONTEST_BANNER)) {
			throw new ApiException(ErrorCode.UPLOAD_REJECTED);
		}
		long maximumBytes = purpose == ImageUploadRequest.Purpose.IMAGE ? MAXIMUM_IMAGE_BYTES : MAXIMUM_BANNER_BYTES;
		String folder = purpose == ImageUploadRequest.Purpose.CONTEST_BANNER
				? CONTEST_IMAGE_FOLDER
				: COMMUNITY_IMAGE_FOLDER;
		return createUpload(folder + user.getId() + "/", request, maximumBytes);
	}

	public ImageUploadDTO createProfileImageUpload(User user, ImageUploadRequest request) {
		ImageUploadRequest.Purpose purpose = request.purpose();
		if (purpose == ImageUploadRequest.Purpose.AVATAR) {
			return createUpload(profileAvatarFolder(user.getId()), request, MAXIMUM_IMAGE_BYTES);
		}
		if (purpose == ImageUploadRequest.Purpose.PROFILE_BANNER) {
			return createUpload(profileBannerFolder(user.getId()), request, MAXIMUM_BANNER_BYTES);
		}
		throw new ApiException(ErrorCode.UPLOAD_REJECTED);
	}

	private ImageUploadDTO createUpload(String folder, ImageUploadRequest request, long maximumBytes) {
		String extension = request.contentType() == null ? null : EXTENSION_BY_CONTENT_TYPE.get(request.contentType());
		if (extension == null || request.size() <= 0 || request.size() > maximumBytes) {
			throw new ApiException(ErrorCode.UPLOAD_REJECTED);
		}

		String objectKey = folder + UUID.randomUUID() + "." + extension;
		PutObjectRequest putRequest = PutObjectRequest.builder()
				.bucket(r2Properties.bucket())
				.key(objectKey)
				.contentType(request.contentType())
				.contentLength(request.size())
				.build();
		String uploadUrl = presigner.presignPutObject(PutObjectPresignRequest.builder()
				.signatureDuration(UPLOAD_LINK_LIFETIME)
				.putObjectRequest(putRequest)
				.build()).url().toString();
		return new ImageUploadDTO(uploadUrl, r2Properties.publicUrlOf(objectKey));
	}

	public static String profileAvatarFolder(Integer userId) {
		return PROFILE_AVATAR_FOLDER + userId + "/";
	}

	public static String profileBannerFolder(Integer userId) {
		return PROFILE_BANNER_FOLDER + userId + "/";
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
