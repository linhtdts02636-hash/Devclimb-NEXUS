package com.devclimb.connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;

// KH-RC-05. FirebaseAuth thật khởi tạo từ service account; chỉ gửi token sai / hết hạn nên không tạo hay đổi dữ liệu nào.
// Lưu ý: SDK có thể từ chối token hỏng ngay trên máy (đọc JWT) mà không gọi Google; các test này chứng minh service
// account nạp được và token xấu bị từ chối đúng kiểu lỗi, không chứng minh được mạng tới Google.
@Tag("real-connection")
class FirebaseTokenVerificationTest {

	private static final Path SERVICE_ACCOUNT = Path.of("src", "main", "resources", "firebase-service-account.json");
	private static final String APP_NAME = "real-connection-test";

	private FirebaseApp app;
	private FirebaseAuth firebaseAuth;

	@BeforeEach
	void initializeFirebase() throws IOException {
		RealConnectionSettings.assumeOrFail(Files.exists(SERVICE_ACCOUNT), "firebase-service-account.json is not present");
		try (InputStream stream = Files.newInputStream(SERVICE_ACCOUNT)) {
			app = FirebaseApp.initializeApp(
					FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(stream)).build(), APP_NAME);
		}
		firebaseAuth = FirebaseAuth.getInstance(app);
	}

	@AfterEach
	void deleteApp() {
		if (app != null) {
			app.delete();
		}
	}

	private static String base64Url(String json) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
	}

	// JWT hợp lệ về cú pháp, ghi hạn đã qua nhưng chữ ký giả: Firebase phải từ chối chứ không được chấp nhận.
	private static String expiredLookingToken() {
		long longAgo = 1_600_000_000L;
		return base64Url("{\"alg\":\"RS256\",\"kid\":\"fake\",\"typ\":\"JWT\"}") + "."
				+ base64Url("{\"iss\":\"https://securetoken.google.com/x\",\"aud\":\"x\",\"sub\":\"u\",\"iat\":"
						+ longAgo + ",\"exp\":" + (longAgo + 3600) + "}")
				+ "." + base64Url("not-a-real-signature");
	}

	@Test
	void garbageTokenIsRejectedWithFirebaseAuthException() {
		assertTimeoutPreemptively(Duration.ofSeconds(30),
				() -> assertThatThrownBy(() -> firebaseAuth.verifyIdToken("this-is-not-a-jwt", true))
						.isInstanceOf(FirebaseAuthException.class));
	}

	@Test
	void expiredTokenIsRejectedWithFirebaseAuthException() {
		assertTimeoutPreemptively(Duration.ofSeconds(30),
				() -> assertThatThrownBy(() -> firebaseAuth.verifyIdToken(expiredLookingToken(), true))
						.isInstanceOf(FirebaseAuthException.class));
	}

	@Test
	void rejectionCarriesAnAuthErrorCode() {
		assertTimeoutPreemptively(Duration.ofSeconds(30), () -> {
			try {
				firebaseAuth.verifyIdToken("this-is-not-a-jwt", true);
			} catch (FirebaseAuthException exception) {
				assertThat(exception.getAuthErrorCode()).isNotNull();
				return;
			}
			throw new AssertionError("verifyIdToken accepted a garbage token");
		});
	}

	@Test
	void serviceAccountFileIsAUsableKeyForTheNamedProject() throws IOException {
		String projectIdInFile = new tools.jackson.databind.ObjectMapper().readTree(Files.readString(SERVICE_ACCOUNT))
				.path("project_id").asString();

		try (InputStream stream = Files.newInputStream(SERVICE_ACCOUNT)) {
			com.google.auth.oauth2.ServiceAccountCredentials credentials = com.google.auth.oauth2.ServiceAccountCredentials
					.fromStream(stream);

			assertThat(projectIdInFile).isNotBlank();
			assertThat(credentials.getProjectId()).isEqualTo(projectIdInFile);
			assertThat(credentials.getPrivateKey()).isNotNull();
		}
		assertThat(app.getName()).isEqualTo(APP_NAME);
	}
}
