package com.devclimb.upload;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.attachment.AttachmentType;
import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;

@ExtendWith(MockitoExtension.class)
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

	private PostAttachmentUploadService uploadService;

	@BeforeEach
	void setUp() {
		R2Properties r2Properties = new R2Properties("account", "key", "secret", "bucket", PUBLIC_BASE_URL);
		uploadService = new PostAttachmentUploadService(imageUploadService, communityAccessService,
				userCommunityRepository, r2Properties);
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

	@Test
	void imageExtensionIsMatchedIgnoringCase() {
		givenActiveMember();
		givenPresignedLink();

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID), request("PHOTO.JPG", ONE_MEGABYTE));

		assertThat(result.contentType()).isEqualTo("image/jpeg");
	}

	@Test
	void imageLargerThanFiveMegabytesIsRejected() {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID),
				request("big.png", PostAttachmentUploadService.MAXIMUM_IMAGE_BYTES + 1)), ErrorCode.ATTACHMENT_REJECTED);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	@Test
	void imageOfExactlyFiveMegabytesIsAccepted() {
		givenActiveMember();
		givenPresignedLink();

		uploadService.createUpload(user(USER_ID), request("max.webp", PostAttachmentUploadService.MAXIMUM_IMAGE_BYTES));

		verify(imageUploadService).createUploadLink(anyString(), eq("image/webp"),
				eq(PostAttachmentUploadService.MAXIMUM_IMAGE_BYTES));
	}

	@Test
	void fileUploadRequiresAttachFilesPermission() {
		givenActiveMember();
		givenPresignedLink();

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID), request("notes.pdf", 2 * ONE_MEGABYTE));

		verify(communityAccessService).requirePermission(USER_ID, COMMUNITY_ID, CommunityPermission.ATTACH_FILES);
		assertThat(result.contentType()).isEqualTo("application/pdf");
		assertThat(result.publicUrl()).endsWith(".pdf");
	}

	@Test
	void memberWithoutAttachFilesPermissionCannotUploadAFile() {
		givenActiveMember();
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService).requirePermission(USER_ID,
				COMMUNITY_ID, CommunityPermission.ATTACH_FILES);

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request("notes.pdf", ONE_MEGABYTE)),
				ErrorCode.PERMISSION_DENIED);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	@Test
	void fileLargerThanTwentyMegabytesIsRejected() {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID),
				request("archive.zip", PostAttachmentUploadService.MAXIMUM_FILE_BYTES + 1)),
				ErrorCode.ATTACHMENT_REJECTED);
	}

	@Test
	void fileBetweenFiveAndTwentyMegabytesIsAccepted() {
		givenActiveMember();
		givenPresignedLink();

		PostAttachmentUploadDTO result = uploadService.createUpload(user(USER_ID),
				request("archive.zip", 15 * ONE_MEGABYTE));

		assertThat(result.contentType()).isEqualTo("application/zip");
	}

	@ParameterizedTest
	@ValueSource(longs = { 0, -1 })
	void emptyOrNegativeSizeIsRejected(long size) {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request("photo.png", size)),
				ErrorCode.ATTACHMENT_REJECTED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "setup.exe", "run.sh", "page.html", "vector.svg", "script.bat", "README", "photo.png.exe",
			"archive.", "", "   " })
	void blockedOrMissingExtensionsAreRejected(String fileName) {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request(fileName, ONE_MEGABYTE)),
				ErrorCode.ATTACHMENT_REJECTED);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	@Test
	void missingFileNameIsRejected() {
		givenActiveMember();

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request(null, ONE_MEGABYTE)),
				ErrorCode.ATTACHMENT_REJECTED);
	}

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

	@Test
	void nonMemberCannotUpload() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(USER_ID, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request("photo.png", ONE_MEGABYTE)),
				ErrorCode.NOT_A_MEMBER);
		verify(imageUploadService, never()).createUploadLink(anyString(), anyString(), anyLong());
	}

	@Test
	void requestWithoutCommunityIsRejected() {
		PostAttachmentUploadRequest request = new PostAttachmentUploadRequest(null, "photo.png", "image/png", 10);

		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), request), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> uploadService.createUpload(user(USER_ID), null), ErrorCode.INVALID_REQUEST);
	}

	@Test
	void ownUploadedUrlIsRecognised() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc.png")).isTrue();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc.pdf")).isTrue();
	}

	@Test
	void urlFromAnotherUsersFolderIsNotAccepted() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/2/abc.png")).isFalse();
		// "posts/10/" bắt đầu bằng "posts/1" nhưng không phải thư mục của người dùng 1.
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/10/abc.png")).isFalse();
	}

	@Test
	void foreignHostOrOtherFolderIsNotAccepted() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, "https://evil.example.com/posts/1/abc.png")).isFalse();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/communities/1/abc.png")).isFalse();
	}

	@Test
	void urlWithBlockedOrMissingExtensionOrNullIsNotAccepted() {
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc.exe")).isFalse();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, PUBLIC_BASE_URL + "/posts/1/abc")).isFalse();
		assertThat(uploadService.isOwnUploadedUrl(USER_ID, null)).isFalse();
	}

	@Test
	void typeIsDerivedFromTheUrlExtension() {
		assertThat(uploadService.typeOfUploadedUrl(PUBLIC_BASE_URL + "/posts/1/a.png")).isEqualTo(AttachmentType.IMAGE);
		assertThat(uploadService.typeOfUploadedUrl(PUBLIC_BASE_URL + "/posts/1/a.GIF")).isEqualTo(AttachmentType.IMAGE);
		assertThat(uploadService.typeOfUploadedUrl(PUBLIC_BASE_URL + "/posts/1/a.pdf")).isEqualTo(AttachmentType.FILE);
	}
}
