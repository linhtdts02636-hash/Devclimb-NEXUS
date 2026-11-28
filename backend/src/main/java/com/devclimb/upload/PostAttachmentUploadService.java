package com.devclimb.upload;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.user.User;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

@Service
public class PostAttachmentUploadService {

	public static final String POST_ATTACHMENT_FOLDER = "posts/";
	public static final long MAXIMUM_IMAGE_BYTES = 5L * 1024 * 1024;
	public static final long MAXIMUM_FILE_BYTES = 20L * 1024 * 1024;

	// Ảnh: đuôi file và content type do server chọn, không tin content type client khai.
	private static final Map<String, String> IMAGE_CONTENT_TYPE_BY_EXTENSION = Map.of(
			"jpg", "image/jpeg",
			"jpeg", "image/jpeg",
			"png", "image/png",
			"webp", "image/webp",
			"gif", "image/gif");

	// File: chỉ nhận các đuôi tài liệu và mã nguồn dưới đây. Không nhận file chạy được, script shell hay HTML/SVG
	// (trình duyệt có thể thực thi chúng khi mở từ link công khai). Mã nguồn được phục vụ dạng text/plain.
	private static final Map<String, String> FILE_CONTENT_TYPE_BY_EXTENSION = Map.ofEntries(
			Map.entry("pdf", "application/pdf"),
			Map.entry("zip", "application/zip"),
			Map.entry("7z", "application/x-7z-compressed"),
			Map.entry("txt", "text/plain"),
			Map.entry("md", "text/plain"),
			Map.entry("csv", "text/csv"),
			Map.entry("json", "application/json"),
			Map.entry("doc", "application/msword"),
			Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
			Map.entry("xls", "application/vnd.ms-excel"),
			Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
			Map.entry("ppt", "application/vnd.ms-powerpoint"),
			Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
			Map.entry("java", "text/plain"),
			Map.entry("py", "text/plain"),
			Map.entry("js", "text/plain"),
			Map.entry("ts", "text/plain"),
			Map.entry("c", "text/plain"),
			Map.entry("cpp", "text/plain"),
			Map.entry("h", "text/plain"),
			Map.entry("cs", "text/plain"),
			Map.entry("go", "text/plain"),
			Map.entry("rs", "text/plain"),
			Map.entry("sql", "text/plain"));

	private final ImageUploadService imageUploadService;
	private final CommunityAccessService communityAccessService;
	private final UserCommunityRepository userCommunityRepository;
	private final R2Properties r2Properties;
	private final S3Client s3Client;

	public PostAttachmentUploadService(ImageUploadService imageUploadService,
			CommunityAccessService communityAccessService, UserCommunityRepository userCommunityRepository,
			R2Properties r2Properties, S3Client s3Client) {
		this.imageUploadService = imageUploadService;
		this.communityAccessService = communityAccessService;
		this.userCommunityRepository = userCommunityRepository;
		this.r2Properties = r2Properties;
		this.s3Client = s3Client;
	}

	@Transactional(readOnly = true)
	public PostAttachmentUploadDTO createUpload(User user, PostAttachmentUploadRequest request) {
		if (request == null || request.communityId() == null) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		if (!userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(user.getId(),
				request.communityId())) {
			throw new ApiException(ErrorCode.NOT_A_MEMBER);
		}

		String extension = extensionOf(request.fileName());
		String imageContentType = IMAGE_CONTENT_TYPE_BY_EXTENSION.get(extension);
		String fileContentType = FILE_CONTENT_TYPE_BY_EXTENSION.get(extension);
		if (imageContentType == null && fileContentType == null) {
			throw new ApiException(ErrorCode.ATTACHMENT_REJECTED);
		}

		boolean isImage = imageContentType != null;
		long maximumBytes = isImage ? MAXIMUM_IMAGE_BYTES : MAXIMUM_FILE_BYTES;
		if (request.size() <= 0 || request.size() > maximumBytes) {
			throw new ApiException(ErrorCode.ATTACHMENT_REJECTED);
		}
		// Ảnh ai là thành viên cũng đăng được; file không phải ảnh cần quyền ATTACH_FILES.
		if (!isImage) {
			communityAccessService.requirePermission(user.getId(), request.communityId(),
					CommunityPermission.ATTACH_FILES);
		}

		String contentType = isImage ? imageContentType : fileContentType;
		String objectKey = folderOf(user.getId()) + UUID.randomUUID() + "." + extension;
		return new PostAttachmentUploadDTO(imageUploadService.createUploadLink(objectKey, contentType, request.size()),
				r2Properties.publicUrlOf(objectKey), contentType);
	}

	// Chỉ link do chính API này cấp cho người dùng đó mới được gắn vào bài viết.
	public boolean isOwnUploadedUrl(Integer userId, String url) {
		if (url == null || !url.startsWith(r2Properties.publicUrlOf(folderOf(userId)))) {
			return false;
		}
		String extension = extensionOf(url);
		return IMAGE_CONTENT_TYPE_BY_EXTENSION.containsKey(extension)
				|| FILE_CONTENT_TYPE_BY_EXTENSION.containsKey(extension);
	}

	// Link đúng dạng vẫn có thể là link tự bịa; hỏi R2 (HeadObject) xem file đã thật sự được upload chưa.
	// Chỉ lỗi "không có file" mới bị coi là link sai; lỗi mạng hay lỗi R2 khác được ném lên như lỗi hệ thống.
	public void requireUploadedObject(String url) {
		String objectKey = url.substring(r2Properties.publicUrlOf("").length());
		try {
			s3Client.headObject(request -> request.bucket(r2Properties.bucket()).key(objectKey));
		} catch (NoSuchKeyException exception) {
			throw new ApiException(ErrorCode.ATTACHMENT_INVALID);
		}
	}

	// Loại suy ra từ đuôi trong link do server tạo, không tin content type client gửi lúc tạo bài.
	public AttachmentType typeOfUploadedUrl(String url) {
		return IMAGE_CONTENT_TYPE_BY_EXTENSION.containsKey(extensionOf(url)) ? AttachmentType.IMAGE
				: AttachmentType.FILE;
	}

	private String folderOf(Integer userId) {
		return POST_ATTACHMENT_FOLDER + userId + "/";
	}

	private String extensionOf(String fileNameOrUrl) {
		if (fileNameOrUrl == null) {
			return "";
		}
		int dotIndex = fileNameOrUrl.lastIndexOf('.');
		int slashIndex = Math.max(fileNameOrUrl.lastIndexOf('/'), fileNameOrUrl.lastIndexOf('\\'));
		if (dotIndex < 0 || dotIndex < slashIndex) {
			return "";
		}
		return fileNameOrUrl.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
	}
}
