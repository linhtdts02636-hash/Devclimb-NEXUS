package com.devclimb.realconnection;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Assumptions;

// Đọc cấu hình kết nối thật từ application.properties cục bộ (đã bị gitignore, không bao giờ commit) hoặc từ biến môi
// trường; thiếu cấu hình thì test được bỏ qua chứ không thất bại, để máy không có thông tin đăng nhập vẫn chạy được.
final class RealConnectionSettings {

	private static final Path APPLICATION_PROPERTIES = Path.of("src", "main", "resources", "application.properties");
	private static final Properties PROPERTIES = load();

	private RealConnectionSettings() {
	}

	private static Properties load() {
		Properties properties = new Properties();
		if (Files.exists(APPLICATION_PROPERTIES)) {
			try (InputStream stream = Files.newInputStream(APPLICATION_PROPERTIES)) {
				properties.load(stream);
			} catch (IOException exception) {
				throw new IllegalStateException("Cannot read " + APPLICATION_PROPERTIES, exception);
			}
		}
		return properties;
	}

	// Biến môi trường theo quy ước của Spring (spring.datasource.url -> SPRING_DATASOURCE_URL) được ưu tiên.
	static String valueOf(String key) {
		String environmentValue = System.getenv(key.toUpperCase().replace('.', '_').replace('-', '_'));
		String value = environmentValue != null && !environmentValue.isBlank() ? environmentValue
				: PROPERTIES.getProperty(key);
		return value == null || value.isBlank() ? null : value.trim();
	}

	static String require(String key) {
		String value = valueOf(key);
		Assumptions.assumeTrue(value != null, "Skipped: no value for " + key + " (set it in application.properties or the environment)");
		return value;
	}
}
