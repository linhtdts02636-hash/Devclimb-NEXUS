package com.devclimb.submission;

import static com.devclimb.support.TestData.assertErrorCode;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import com.devclimb.common.exception.ErrorCode;

// Lớp này kiểm thử các kịch bản của hàm header và wrapper bằng JUnit 5 và Mockito.
class FunctionHeaderAndWrapperTest {

	private final SubmissionWrapper wrapper = new SubmissionWrapper(new DefaultResourceLoader());

	// Tình huống: extract hàm tên parses python java và java script headers. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void extractFunctionName_parsesPythonJavaAndJavaScriptHeaders() {
		assertThat(FunctionHeader.extractFunctionName("def twoSum(nums, target):")).isEqualTo("twoSum");
		assertThat(FunctionHeader.extractFunctionName("public int[] solve_puzzle(int n) {")).isEqualTo("solve_puzzle");
		assertThat(FunctionHeader.extractFunctionName("function climbStairs(n) {")).isEqualTo("climbStairs");
	}

	// Tình huống: extract hàm tên từ chối null hoặc malformed header. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void extractFunctionName_rejectsNullOrMalformedHeader() {
		assertErrorCode(() -> FunctionHeader.extractFunctionName(null), ErrorCode.INVALID_FUNCTION_HEADER);
		assertErrorCode(() -> FunctionHeader.extractFunctionName("no_parentheses_here"),
				ErrorCode.INVALID_FUNCTION_HEADER);
	}

	// Tình huống: wrap substitutes hàm tên cho python và java script. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void wrap_substitutesFunctionNameForPythonAndJavaScript() {
		String py = wrapper.wrap("def solve(x):\n    return x", 113, "solve");
		assertThat(py).startsWith("def solve(x):\n    return x\n");
		assertThat(py).contains("solve");
		assertThat(py).doesNotContain("{FUNCT}");

		String js = wrapper.wrap("function solve(x) { return x; }", 102, "solve");
		assertThat(js).doesNotContain("{FUNCT}");
	}

	// Tình huống: wrap substitutes lớp và hàm cho java và từ chối thiếu lớp. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void wrap_substitutesClassAndFunctionForJavaAndRejectsMissingClass() {
		String java = wrapper.wrap("class MySolution { public int solve(int x) { return x; } }", 62, "solve");
		assertThat(java).contains("MySolution");
		assertThat(java).doesNotContain("{CLASS}");
		assertThat(java).doesNotContain("{FUNCT}");

		assertErrorCode(() -> wrapper.wrap("int solve(int x) { return x; }", 62, "solve"),
				ErrorCode.INVALID_SOURCE_CODE);
	}

	// Tình huống: wrap ném language không supported khi template thiếu. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void wrap_throwsLanguageNotSupportedWhenTemplateMissing() {
		assertErrorCode(() -> wrapper.wrap("code", 9999, "solve"), ErrorCode.LANGUAGE_NOT_SUPPORTED);
	}
}
