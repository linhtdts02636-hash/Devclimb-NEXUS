package com.devclimb.common.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);
	private static final String REJECTED_REQUEST_MESSAGE = "The request could not be processed.";

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ApiErrorResponse> handleApiException(ApiException exception) {
		ErrorCode errorCode = exception.getErrorCode();
		return ResponseEntity.status(errorCode.getHttpStatus())
				.body(new ApiErrorResponse(errorCode.name(), exception.getMessage()));
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException exception) {
		logger.warn("Database constraint violated", exception);
		return respondWith(ErrorCode.ACCOUNT_CONFLICT);
	}

	@ExceptionHandler({
			HttpMessageNotReadableException.class,
			MethodArgumentTypeMismatchException.class,
			MethodArgumentNotValidException.class
	})
	public ResponseEntity<ApiErrorResponse> handleBadRequest() {
		return respondWith(ErrorCode.INVALID_REQUEST);
	}

	// Trình duyệt đóng kết nối SSE (chuyển trang, đóng tab) là chuyện bình thường, không có ai để trả lời nữa.
	@ExceptionHandler(AsyncRequestNotUsableException.class)
	public void handleClientDisconnected() {
		logger.debug("Client disconnected from an async response");
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleUnexpectedException(Exception exception) {
		if (exception instanceof ErrorResponse frameworkError) {
			HttpStatusCode statusCode = frameworkError.getStatusCode();
			return ResponseEntity.status(statusCode)
					.body(new ApiErrorResponse(String.valueOf(statusCode.value()), REJECTED_REQUEST_MESSAGE));
		}
		logger.error("Unexpected error", exception);
		return respondWith(ErrorCode.INTERNAL_ERROR);
	}

	private ResponseEntity<ApiErrorResponse> respondWith(ErrorCode errorCode) {
		return ResponseEntity.status(errorCode.getHttpStatus()).body(ApiErrorResponse.from(errorCode));
	}
}
