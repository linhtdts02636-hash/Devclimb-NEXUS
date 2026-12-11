package com.devclimb.judge0;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

// Kiểm thử kết nối thật tới Judge0 CE tại ranh giới tích hợp (LI-RC-01).
@Tag("real-connection")
class Judge0ClientRealConnectionTest {

	@Test
	void submitAndAwaitBatch_gradesAcceptedAndWrongAnswerAgainstLiveJudge0() {
		// Gửi batch Python 3 (id=71) gồm 1 case đúng và 1 case sai để xác minh kết nối và giải mã output từ Judge0 thật.
		Judge0Client client = new Judge0Client("https://ce.judge0.com", "", 700L, 40);

		List<Judge0Testcase> testcases = List.of(
				new Judge0Testcase(1, "41\n", "42\n"),
				new Judge0Testcase(2, "41\n", "999\n"));

		List<String> tokens = client.submitBatch("print(int(input()) + 1)", 71, testcases);
		assertThat(tokens).hasSize(2);

		List<JsonNode> results = client.awaitBatch(tokens);
		assertThat(results).hasSize(2);
		assertThat(results.get(0).path("status").path("id").asInt()).isEqualTo(3);
		assertThat(Judge0Client.decodeBase64(results.get(0).path("stdout").asText()).trim()).isEqualTo("42");
		assertThat(results.get(1).path("status").path("id").asInt()).isEqualTo(4);
	}
}
