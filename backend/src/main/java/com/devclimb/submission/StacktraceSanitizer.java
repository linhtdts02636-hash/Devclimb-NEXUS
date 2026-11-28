package com.devclimb.submission;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Làm sạch stderr / compile_output từ Judge0: bỏ đường dẫn sandbox và không để lộ số dòng thuộc phần wrapper.
final class StacktraceSanitizer {

	private static final Pattern PYTHON_FRAME = Pattern.compile("^\\s*File \"[^\"]+\", line (\\d+)(?:, in (.+))?$");
	private static final Pattern JS_FRAME = Pattern.compile("^\\s*at\\s+.*\\bscript\\.(?:js|ts):(\\d+)(?::\\d+)?\\)?\\s*$");
	private static final Pattern JAVA_FRAME = Pattern.compile("^\\s*at\\s+Main\\.[^\\(]+\\(Main\\.java:(\\d+)\\)\\s*$");
	private static final Pattern PHP_FRAME = Pattern.compile("^#\\d+\\s+.*\\bscript\\.php\\((\\d+)\\):.*$");
	private static final Pattern LINE_REF = Pattern.compile("\\b(Main\\.java|script\\.js|script\\.ts|script\\.php|main\\.cpp):(\\d+)\\b");

	private StacktraceSanitizer() {
	}

	static int countLines(String sourceCode) {
		if (sourceCode == null || sourceCode.isEmpty()) {
			return 1;
		}
		return sourceCode.split("\\r?\\n", -1).length;
	}

	static String sanitize(String output, int userLineCount) {
		if (output == null || output.isBlank()) {
			return output == null ? "" : output;
		}
		int maxLine = Math.max(1, userLineCount);
		String normalized = output.replace("/box/", "");
		String[] rawLines = normalized.split("\\r?\\n", -1);
		List<String> kept = new ArrayList<>(rawLines.length);

		for (int index = 0; index < rawLines.length; index++) {
			String line = rawLines[index];

			Matcher pyMatcher = PYTHON_FRAME.matcher(line);
			if (pyMatcher.matches()) {
				int lineNumber = parseLineNumber(pyMatcher.group(1));
				if (lineNumber > maxLine) {
					// Bỏ qua dòng frame của wrapper và dòng code xem trước ngay sau nó (nếu có).
					if (index + 1 < rawLines.length && rawLines[index + 1].startsWith("    ")) {
						index++;
					}
					continue;
				}
			}

			Matcher jsMatcher = JS_FRAME.matcher(line);
			if (jsMatcher.matches() && parseLineNumber(jsMatcher.group(1)) > maxLine) {
				continue;
			}

			Matcher javaMatcher = JAVA_FRAME.matcher(line);
			if (javaMatcher.matches() && parseLineNumber(javaMatcher.group(1)) > maxLine) {
				continue;
			}

			Matcher phpMatcher = PHP_FRAME.matcher(line);
			if (phpMatcher.matches() && parseLineNumber(phpMatcher.group(1)) > maxLine) {
				continue;
			}

			kept.add(clampLineReferences(line, maxLine));
		}

		return String.join("\n", kept).trim();
	}

	private static String clampLineReferences(String line, int maxLine) {
		Matcher matcher = LINE_REF.matcher(line);
		StringBuilder buffer = new StringBuilder();
		while (matcher.find()) {
			int lineNumber = parseLineNumber(matcher.group(2));
			String replacement = lineNumber > maxLine
					? matcher.group(1) + ":" + maxLine
					: matcher.group(0);
			matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
		}
		matcher.appendTail(buffer);
		return buffer.toString();
	}

	private static int parseLineNumber(String text) {
		try {
			return Integer.parseInt(text);
		} catch (NumberFormatException exception) {
			return 0;
		}
	}
}
