package com.devclimb.puzzle;

import static com.devclimb.support.TestData.assertErrorCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.common.exception.ErrorCode;
import com.devclimb.judge0.Judge0Client;
import com.devclimb.judge0.Judge0Exception;
import com.devclimb.judge0.Judge0TimeoutException;
import com.devclimb.language.Language;
import com.devclimb.puzzle.FunctionHeaderValidator.LanguageHeader;
import com.devclimb.submission.SubmissionWrapper;

import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của hàm header validator bằng JUnit 5 và Mockito.
class FunctionHeaderValidatorTest {

	private static final ObjectMapper JSON = new ObjectMapper();

	@Mock
	private SubmissionWrapper submissionWrapper;
	@Mock
	private Judge0Client judge0Client;

	@InjectMocks
	private FunctionHeaderValidator validator;

	private String b64(String value) {
		return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
	}

	// Tình huống: xác thực builds probe cho python java và js và passes khi compiled. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void validate_buildsProbeForPythonJavaAndJsAndPassesWhenCompiled() throws Exception {
		when(submissionWrapper.wrap(anyString(), anyInt(), anyString())).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenReturn(List.of("tok"));
		when(judge0Client.awaitBatch(List.of("tok")))
				.thenReturn(List.of(JSON.readTree("{\"status\":{\"id\":3},\"compile_output\":null,\"stderr\":null}")));

		validator.validate(List.of(
				new LanguageHeader(new Language(71, "Python"), "def solve(nums):"),
				new LanguageHeader(new Language(62, "Java"), "public int solve(int[] nums) {"),
				new LanguageHeader(new Language(63, "JavaScript"), "function solve(nums) {")));

		ArgumentCaptor<String> probeCaptor = ArgumentCaptor.forClass(String.class);
		verify(submissionWrapper).wrap(probeCaptor.capture(), eq(71), eq("solve"));
		verify(submissionWrapper).wrap(probeCaptor.capture(), eq(62), eq("solve"));
		verify(submissionWrapper).wrap(probeCaptor.capture(), eq(63), eq("solve"));

		List<String> probes = probeCaptor.getAllValues();
		assertThat(probes.get(0)).contains("pass");
		assertThat(probes.get(1)).contains("class Solution").contains("UnsupportedOperationException");
		assertThat(probes.get(2)).endsWith("}");
	}

	// Tình huống: xác thực ném compile lỗi trên status6 hoặc syntax pattern. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void validate_throwsCompileErrorOnStatus6OrSyntaxPattern() throws Exception {
		when(submissionWrapper.wrap(anyString(), anyInt(), anyString())).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenReturn(List.of("tok"));

		when(judge0Client.awaitBatch(List.of("tok"))).thenReturn(List.of(
				JSON.readTree("{\"status\":{\"id\":6},\"compile_output\":\"" + b64("bad") + "\",\"stderr\":null}")));
		assertErrorCode(() -> validator.validate(List.of(new LanguageHeader(new Language(62, "Java"), "int f() {"))),
				ErrorCode.FUNCTION_HEADER_COMPILE_ERROR);

		when(judge0Client.awaitBatch(List.of("tok"))).thenReturn(List.of(
				JSON.readTree("{\"status\":{\"id\":11},\"compile_output\":null,\"stderr\":\""
						+ b64("SyntaxError: invalid syntax") + "\"}")));
		assertErrorCode(() -> validator.validate(List.of(new LanguageHeader(new Language(71, "Python"), "def f(:"))),
				ErrorCode.FUNCTION_HEADER_COMPILE_ERROR);
	}

	// Tình huống: xác thực maps Judge0 timeout và unavailable. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void validate_mapsJudge0TimeoutAndUnavailable() {
		when(submissionWrapper.wrap(anyString(), anyInt(), anyString())).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenThrow(new Judge0TimeoutException("slow"));
		assertErrorCode(() -> validator.validate(List.of(new LanguageHeader(new Language(71, "Python"), "def f():"))),
				ErrorCode.JUDGE0_TIMEOUT);

		doThrow(new Judge0Exception("down")).when(judge0Client).submitBatch(anyString(), anyInt(), any());
		assertErrorCode(() -> validator.validate(List.of(new LanguageHeader(new Language(71, "Python"), "def f():"))),
				ErrorCode.JUDGE0_UNAVAILABLE);
	}
}
