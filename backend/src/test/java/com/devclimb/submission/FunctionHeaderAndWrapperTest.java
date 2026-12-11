package com.devclimb.submission;

import static com.devclimb.support.TestData.assertErrorCode;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import com.devclimb.common.exception.ErrorCode;

@Tag("unit")
class FunctionHeaderAndWrapperTest {

	private final SubmissionWrapper wrapper = new SubmissionWrapper(new DefaultResourceLoader());

	@Test
	void extractFunctionName_parsesPythonJavaAndJavaScriptHeaders() {
		assertThat(FunctionHeader.extractFunctionName("def twoSum(nums, target):")).isEqualTo("twoSum");
		assertThat(FunctionHeader.extractFunctionName("public int[] solve_puzzle(int n) {")).isEqualTo("solve_puzzle");
		assertThat(FunctionHeader.extractFunctionName("function climbStairs(n) {")).isEqualTo("climbStairs");
	}

	@Test
	void extractFunctionName_rejectsNullOrMalformedHeader() {
		assertErrorCode(() -> FunctionHeader.extractFunctionName(null), ErrorCode.INVALID_FUNCTION_HEADER);
		assertErrorCode(() -> FunctionHeader.extractFunctionName("no_parentheses_here"),
				ErrorCode.INVALID_FUNCTION_HEADER);
	}

	@Test
	void wrap_substitutesFunctionNameForPythonAndJavaScript() {
		String py = wrapper.wrap("def solve(x):\n    return x", 113, "solve");
		assertThat(py).startsWith("def solve(x):\n    return x\n");
		assertThat(py).contains("solve");
		assertThat(py).doesNotContain("{FUNCT}");

		String js = wrapper.wrap("function solve(x) { return x; }", 102, "solve");
		assertThat(js).doesNotContain("{FUNCT}");
	}

	@Test
	void wrap_substitutesClassAndFunctionForJavaAndRejectsMissingClass() {
		String java = wrapper.wrap("class MySolution { public int solve(int x) { return x; } }", 62, "solve");
		assertThat(java).contains("MySolution");
		assertThat(java).doesNotContain("{CLASS}");
		assertThat(java).doesNotContain("{FUNCT}");

		assertErrorCode(() -> wrapper.wrap("int solve(int x) { return x; }", 62, "solve"),
				ErrorCode.INVALID_SOURCE_CODE);
	}

	@Test
	void wrap_throwsLanguageNotSupportedWhenTemplateMissing() {
		assertErrorCode(() -> wrapper.wrap("code", 9999, "solve"), ErrorCode.LANGUAGE_NOT_SUPPORTED);
	}
}
