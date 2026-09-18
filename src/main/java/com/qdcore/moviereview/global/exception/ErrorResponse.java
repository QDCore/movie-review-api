package com.qdcore.moviereview.global.exception;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.validation.BindingResult;

public record ErrorResponse(
		LocalDateTime timestamp,
		int status,
		String code,
		String message,
		List<FieldError> errors
) {

	public record FieldError(String field, String rejectedValue, String reason) {
	}

	public static ErrorResponse of(ErrorCode errorCode) {
		return new ErrorResponse(
				LocalDateTime.now(),
				errorCode.getStatus().value(),
				errorCode.getCode(),
				errorCode.getMessage(),
				List.of()
		);
	}

	public static ErrorResponse of(ErrorCode errorCode, String message) {
		return new ErrorResponse(
				LocalDateTime.now(),
				errorCode.getStatus().value(),
				errorCode.getCode(),
				message,
				List.of()
		);
	}

	public static ErrorResponse of(ErrorCode errorCode, BindingResult bindingResult) {
		List<FieldError> fieldErrors = bindingResult.getFieldErrors().stream()
				.map(error -> new FieldError(
						error.getField(),
						error.getRejectedValue() == null ? "" : error.getRejectedValue().toString(),
						error.getDefaultMessage()
				))
				.toList();

		return new ErrorResponse(
				LocalDateTime.now(),
				errorCode.getStatus().value(),
				errorCode.getCode(),
				errorCode.getMessage(),
				fieldErrors
		);
	}
}
