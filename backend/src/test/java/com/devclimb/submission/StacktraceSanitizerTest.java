package com.devclimb.submission;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class StacktraceSanitizerTest {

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
