package com.devclimb.upload;

import static com.devclimb.support.TestData.user;
import static com.devclimb.support.WebMvcSupport.BEARER_EXPIRED;
import static com.devclimb.support.WebMvcSupport.BEARER_VALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.support.WebMvcSupport;
import com.devclimb.user.User;
import com.google.firebase.auth.FirebaseAuth;

// KH-I-04. Upload đi bằng URL ký sẵn: API nhận mô tả file (loại, dung lượng) dạng JSON và trả về uploadUrl / publicUrl;
// việc từ chối file quá lớn hoặc sai loại do service quyết định và được controller chuyển thành HTTP 400.
@WebMvcTest(controllers = UploadController.class)
@Import(WebMvcSupport.FirebaseFilterConfiguration.class)
@Tag("controller")
class UploadControllerTest {

	private static final String IMAGE_BODY = "{\"purpose\":\"IMAGE\",\"contentType\":\"image/png\",\"size\":1024}";
	private static final String ATTACHMENT_BODY = "{\"communityId\":10,\"fileName\":\"notes.pdf\","
			+ "\"contentType\":\"application/pdf\",\"size\":2048}";

	@Autowired
	private WebApplicationContext webApplicationContext;
	@Autowired
	private FirebaseAuth firebaseAuth;
	@MockitoBean
	private AuthenticationService authenticationService;
	@MockitoBean
	private ImageUploadService imageUploadService;
	@MockitoBean
	private PostAttachmentUploadService postAttachmentUploadService;
	private MockMvc mockMvc;

	@BeforeEach
	void givenSignedInUser() {
		WebMvcSupport.acceptValidTokenAndRejectExpiredOne(firebaseAuth);
		mockMvc = WebMvcSupport.mockMvcWithFirebaseFilter(webApplicationContext, firebaseAuth);
		reset(authenticationService, imageUploadService, postAttachmentUploadService);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(5));
	}

	@Test
	void validImageReturnsTheUploadAndPublicUrls() throws Exception {
		when(imageUploadService.createImageUpload(any(), any()))
				.thenReturn(new ImageUploadDTO("https://r2.example/put", "https://cdn.example/images/5/a.png"));

		mockMvc.perform(post("/api/uploads/image").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(IMAGE_BODY))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.uploadUrl").value("https://r2.example/put"))
				.andExpect(jsonPath("$.publicUrl").value("https://cdn.example/images/5/a.png"));
	}

	@Test
	void imageRequestIsPassedToTheServiceForTheSignedInUser() throws Exception {
		when(imageUploadService.createImageUpload(any(), any())).thenReturn(new ImageUploadDTO("u", "p"));

		mockMvc.perform(post("/api/uploads/image").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(IMAGE_BODY)).andExpect(status().isOk());

		ArgumentCaptor<ImageUploadRequest> request = ArgumentCaptor.forClass(ImageUploadRequest.class);
		verify(imageUploadService).createImageUpload(any(User.class), request.capture());
		assertThat(request.getValue().purpose()).isEqualTo(ImageUploadRequest.Purpose.IMAGE);
		assertThat(request.getValue().contentType()).isEqualTo("image/png");
		assertThat(request.getValue().size()).isEqualTo(1024);
	}

	@Test
	void imageWithWrongTypeOrTooBigIsRejectedWith400() throws Exception {
		when(imageUploadService.createImageUpload(any(), any())).thenThrow(new ApiException(ErrorCode.UPLOAD_REJECTED));

		mockMvc.perform(post("/api/uploads/image").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"purpose\":\"IMAGE\",\"contentType\":\"application/zip\",\"size\":99999999}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UPLOAD_REJECTED"));
	}

	@Test
	void imageWithAnUnknownPurposeIsABadRequestBeforeReachingTheService() throws Exception {
		mockMvc.perform(post("/api/uploads/image").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"purpose\":\"NOT_A_PURPOSE\",\"contentType\":\"image/png\",\"size\":10}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

		verifyNoInteractions(imageUploadService);
	}

	@Test
	void imageWithAMalformedBodyIsABadRequest() throws Exception {
		mockMvc.perform(post("/api/uploads/image").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{not json"))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(imageUploadService);
	}

	@Test
	void imageWithoutABodyIsABadRequest() throws Exception {
		mockMvc.perform(post("/api/uploads/image").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().is4xxClientError());

		verifyNoInteractions(imageUploadService);
	}

	@Test
	void validAttachmentReturnsUrlsAndTheServerChosenContentType() throws Exception {
		when(postAttachmentUploadService.createUpload(any(), any())).thenReturn(
				new PostAttachmentUploadDTO("https://r2.example/put", "https://cdn.example/posts/5/notes.pdf",
						"application/pdf"));

		mockMvc.perform(post("/api/uploads/post-attachment").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ATTACHMENT_BODY))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.uploadUrl").value("https://r2.example/put"))
				.andExpect(jsonPath("$.publicUrl").value("https://cdn.example/posts/5/notes.pdf"))
				.andExpect(jsonPath("$.contentType").value("application/pdf"));
	}

	@Test
	void attachmentOverTheSizeLimitOrWithABlockedTypeIsRejectedWith400() throws Exception {
		when(postAttachmentUploadService.createUpload(any(), any()))
				.thenThrow(new ApiException(ErrorCode.ATTACHMENT_REJECTED));

		mockMvc.perform(post("/api/uploads/post-attachment").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"communityId\":10,\"fileName\":\"virus.exe\",\"contentType\":\"application/x-msdownload\","
						+ "\"size\":99999999}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ATTACHMENT_REJECTED"));
	}

	@Test
	void attachmentForACommunityTheUserCannotPostInIsRejected() throws Exception {
		when(postAttachmentUploadService.createUpload(any(), any()))
				.thenThrow(new ApiException(ErrorCode.NOT_A_MEMBER));

		mockMvc.perform(post("/api/uploads/post-attachment").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ATTACHMENT_BODY))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
	}

	@Test
	void anonymousUploadRequestsAreUnauthorized() throws Exception {
		mockMvc.perform(post("/api/uploads/image").contentType(MediaType.APPLICATION_JSON).content(IMAGE_BODY))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("MISSING_TOKEN"));
		mockMvc.perform(post("/api/uploads/post-attachment").contentType(MediaType.APPLICATION_JSON)
				.content(ATTACHMENT_BODY)).andExpect(status().isUnauthorized());

		verifyNoInteractions(imageUploadService, postAttachmentUploadService);
	}

	@Test
	void expiredTokenCannotRequestAnUpload() throws Exception {
		mockMvc.perform(post("/api/uploads/image").header(HttpHeaders.AUTHORIZATION, BEARER_EXPIRED)
				.contentType(MediaType.APPLICATION_JSON).content(IMAGE_BODY))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

		verifyNoInteractions(imageUploadService);
	}
}
