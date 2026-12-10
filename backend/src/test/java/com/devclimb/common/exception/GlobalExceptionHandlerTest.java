package com.devclimb.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

// Lớp này kiểm thử các kịch bản của global ngoại lệ handler bằng JUnit 5 và Mockito.
class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	// Tình huống: maps API data integrity bad yêu cầu và unexpected exceptions. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void mapsApiDataIntegrityBadRequestAndUnexpectedExceptions() {
		ResponseEntity<ApiErrorResponse> api = handler.handleApiException(new ApiException(ErrorCode.PUZZLE_NOT_FOUND));
		assertThat(api.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(api.getBody().code()).isEqualTo("PUZZLE_NOT_FOUND");

		ResponseEntity<ApiErrorResponse> conflict = handler
				.handleDataIntegrityViolation(new DataIntegrityViolationException("dup"));
		assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
		assertThat(conflict.getBody().code()).isEqualTo("ACCOUNT_CONFLICT");

		ResponseEntity<ApiErrorResponse> bad = handler.handleBadRequest();
		assertThat(bad.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(bad.getBody().code()).isEqualTo("INVALID_REQUEST");

		ResponseEntity<ApiErrorResponse> framework = handler
				.handleUnexpectedException(new ResponseStatusException(HttpStatus.NOT_FOUND, "missing"));
		assertThat(framework.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(framework.getBody().code()).isEqualTo("404");

		ResponseEntity<ApiErrorResponse> internal = handler.handleUnexpectedException(new RuntimeException("boom"));
		assertThat(internal.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(internal.getBody().code()).isEqualTo("INTERNAL_ERROR");
	}
}
