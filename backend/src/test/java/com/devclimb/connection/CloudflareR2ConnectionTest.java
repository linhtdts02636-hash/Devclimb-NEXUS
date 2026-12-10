package com.devclimb.connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

// KH-RC-04. Tải một ảnh 1x1 lên bucket R2 thật, kiểm tra public URL trả về 200, rồi xoá object; object luôn bị xoá
// kể cả khi test thất bại giữa chừng.
@Tag("real-connection")
class CloudflareR2ConnectionTest {

	// PNG 1x1 trong suốt, đủ nhỏ để nhúng thẳng vào test.
	private static final byte[] TINY_PNG = Base64.getDecoder().decode(
			"iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

	private S3Client client;
	private String bucket;
	private String publicBaseUrl;
	private String objectKey;

	@BeforeEach
	void connectToR2() {
		String accountId = RealConnectionSettings.require("r2.account-id");
		String accessKeyId = RealConnectionSettings.require("r2.access-key-id");
		String secretAccessKey = RealConnectionSettings.require("r2.secret-access-key");
		bucket = RealConnectionSettings.require("r2.bucket");
		publicBaseUrl = RealConnectionSettings.require("r2.public-base-url").replaceAll("/+$", "");
		client = S3Client.builder().region(Region.of("auto"))
				.endpointOverride(URI.create("https://" + accountId + ".r2.cloudflarestorage.com"))
				.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
				.serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build()).build();
		objectKey = "real-connection-test/" + UUID.randomUUID() + ".png";
	}

	@AfterEach
	void deleteTestObject() {
		if (client != null) {
			try {
				client.deleteObject(request -> request.bucket(bucket).key(objectKey));
			} finally {
				client.close();
			}
		}
	}

	private int publicStatusOfTestObject() throws Exception {
		HttpResponse<Void> response = HttpClient.newHttpClient().send(
				HttpRequest.newBuilder(URI.create(publicBaseUrl + "/" + objectKey)).timeout(Duration.ofSeconds(20)).GET()
						.build(),
				HttpResponse.BodyHandlers.discarding());
		return response.statusCode();
	}

	@Test
	void uploadedImageIsServedFromThePublicUrlAndThenRemoved() throws Exception {
		client.putObject(PutObjectRequest.builder().bucket(bucket).key(objectKey).contentType("image/png").build(),
				RequestBody.fromBytes(TINY_PNG));

		assertThat(client.headObject(HeadObjectRequest.builder().bucket(bucket).key(objectKey).build())
				.contentLength()).isEqualTo(TINY_PNG.length);
		assertThat(publicStatusOfTestObject()).isEqualTo(200);

		client.deleteObject(request -> request.bucket(bucket).key(objectKey));

		assertThatThrownBy(() -> client.headObject(HeadObjectRequest.builder().bucket(bucket).key(objectKey).build()))
				.isInstanceOf(NoSuchKeyException.class);
	}

	@Test
	void missingObjectIsNotServedFromThePublicUrl() throws Exception {
		assertThat(publicStatusOfTestObject()).isIn(403, 404);
	}
}
