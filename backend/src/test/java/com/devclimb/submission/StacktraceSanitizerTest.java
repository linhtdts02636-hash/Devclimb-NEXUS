package com.devclimb.submission;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// Lớp này kiểm thử các kịch bản của ngăn xếp sanitizer bằng JUnit 5 và Mockito.
class StacktraceSanitizerTest {

	// Tình huống: sanitize drops python wrapper frame và keeps người dùng frame. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void sanitize_dropsPythonWrapperFrameAndKeepsUserFrame() {
		String raw = """
				Traceback (most recent call last):
				  File "/box/script.py", line 25, in <module>
				    result = two_sum(*args)
				  File "/box/script.py", line 3, in two_sum
				    return 1 / 0
				ZeroDivisionError: division by zero
				""";

		String cleaned = StacktraceSanitizer.sanitize(raw, 6);

		assertThat(cleaned).doesNotContain("line 25");
		assertThat(cleaned).doesNotContain("two_sum(*args)");
		assertThat(cleaned).doesNotContain("/box/");
		assertThat(cleaned).contains("File \"script.py\", line 3, in two_sum");
		assertThat(cleaned).contains("ZeroDivisionError: division by zero");
	}

	// Tình huống: sanitize drops java script wrapper và clamps eof compile lines. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void sanitize_dropsJavaScriptWrapperAndClampsEofCompileLines() {
		String jsRaw = """
				ReferenceError: x is not defined
				    at twoSum (/box/script.js:4:5)
				    at Object.<anonymous> (/box/script.js:22:16)
				""";

		String jsCleaned = StacktraceSanitizer.sanitize(jsRaw, 6);

		assertThat(jsCleaned).contains("at twoSum (script.js:4:5)");
		assertThat(jsCleaned).doesNotContain("script.js:22");

		String javaCompile = "Main.java:14: error: reached end of file while parsing";
		String javaCleaned = StacktraceSanitizer.sanitize(javaCompile, 8);
		assertThat(javaCleaned).isEqualTo("Main.java:8: error: reached end of file while parsing");
	}
}
