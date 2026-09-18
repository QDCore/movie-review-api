package com.qdcore.moviereview.global.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.global.exception.ErrorResponse;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * 필터 단계에서 발생한 오류는 @RestControllerAdvice 가 잡지 못하므로,
 * 여기서 직접 동일한 형식의 JSON 응답을 내려준다.
 */
@Component
@RequiredArgsConstructor
public class SecurityResponseWriter {

	private final ObjectMapper objectMapper;

	public void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
		response.setStatus(errorCode.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getWriter(), ErrorResponse.of(errorCode));
	}
}
