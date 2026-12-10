package com.devclimb.judge0;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;

// Lớp này kiểm thử các kịch bản của Judge0 client bằng JUnit 5 và Mockito.
class Judge0ClientTest {

	private HttpServer server;
	private String baseUrl;

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress(0), 0);
		server.start();
		baseUrl = "http://localhost:" + server.getAddress().getPort();
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
	}

	private void respond(String path, Function<HttpExchange, Response> handler) {
		server.createContext(path, exchange -> {
			Response res = handler.apply(exchange);
			byte[] body = res.body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(res.status, body.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		});
	}

	private record Response(int status, String body) {
	}

	// Tình huống: nộp batch gửi auth header và parses tokens. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void submitBatch_sendsAuthHeaderAndParsesTokens() {
		AtomicInteger sawAuthHeader = new AtomicInteger();
		respond("/submissions/batch", exchange -> {
			if ("secret-token".equals(exchange.getRequestHeaders().getFirst("X-Auth-Token"))) {
				sawAuthHeader.incrementAndGet();
			}
			return new Response(200, "[{\"token\":\"t-1\"},{\"token\":\"t-2\"}]");
		});

		Judge0Client client = new Judge0Client(baseUrl, "secret-token", 1, 3);
		List<String> tokens = client.submitBatch("print(1)", 71, List.of(
				new Judge0Testcase(1, "in1", "out1"),
				new Judge0Testcase(2, "in2", "out2")));

		assertThat(sawAuthHeader.get()).isEqualTo(1);
		assertThat(tokens).containsExactly("t-1", "t-2");
	}

	// Tình huống: nộp batch ném trên không hợp lệ phản hồi hoặc http lỗi. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void submitBatch_throwsOnInvalidResponseOrHttpError() {
		respond("/submissions/batch", exchange -> new Response(500, "{\"error\":\"boom\"}"));
		Judge0Client client = new Judge0Client(baseUrl, "", 1, 2);

		assertThatThrownBy(() -> client.submitBatch("code", 71, List.of(new Judge0Testcase(1, "a", "b"))))
				.isInstanceOf(Judge0Exception.class);
	}

	// Tình huống: await batch polls until finished và reorders bằng token. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void awaitBatch_pollsUntilFinishedAndReordersByToken() {
		AtomicInteger polls = new AtomicInteger();
		respond("/submissions/batch", exchange -> {
			int attempt = polls.incrementAndGet();
			if (attempt == 1) {
				// Vòng đầu còn 1 testcase đang chạy (status id = 2).
				return new Response(200,
						"{\"submissions\":[{\"token\":\"t-1\",\"status\":{\"id\":3}},{\"token\":\"t-2\",\"status\":{\"id\":2}}]}");
			}
			// Vòng sau trả ngược thứ tự token để kiểm tra bước sắp xếp lại.
			return new Response(200,
					"{\"submissions\":[{\"token\":\"t-2\",\"status\":{\"id\":3}},{\"token\":\"t-1\",\"status\":{\"id\":4}}]}");
		});

		Judge0Client client = new Judge0Client(baseUrl, "", 1, 5);
		List<JsonNode> results = client.awaitBatch(List.of("t-1", "t-2"));

		assertThat(polls.get()).isEqualTo(2);
		assertThat(results).hasSize(2);
		assertThat(results.get(0).path("token").asText()).isEqualTo("t-1");
		assertThat(results.get(1).path("token").asText()).isEqualTo("t-2");
	}

	// Tình huống: await batch ném timeout khi max attempts exceeded. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void awaitBatch_throwsTimeoutWhenMaxAttemptsExceeded() {
		respond("/submissions/batch", exchange -> new Response(200,
				"{\"submissions\":[{\"token\":\"t-1\",\"status\":{\"id\":1}}]}"));

		Judge0Client client = new Judge0Client(baseUrl, "", 1, 2);

		assertThatThrownBy(() -> client.awaitBatch(List.of("t-1")))
				.isInstanceOf(Judge0TimeoutException.class);
	}

	// Tình huống: decode base64 decodes hợp lệ và xử lý null hoặc malformed input. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void decodeBase64_decodesValidAndHandlesNullOrMalformedInput() {
		String encoded = Base64.getEncoder().encodeToString("hello\n".getBytes(StandardCharsets.UTF_8));
		assertThat(Judge0Client.decodeBase64(encoded)).isEqualTo("hello\n");
		assertThat(Judge0Client.decodeBase64(null)).isEmpty();
		assertThat(Judge0Client.decodeBase64("   ")).isEmpty();
		assertThat(Judge0Client.decodeBase64("not-valid-base64!!!")).isEmpty();
	}
}
