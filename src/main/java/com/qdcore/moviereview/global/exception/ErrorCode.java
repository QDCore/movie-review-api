package com.qdcore.moviereview.global.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public enum ErrorCode {

	// 공통
	INVALID_INPUT_VALUE(HttpStatus.BAD_REQUEST, "C001", "입력값이 올바르지 않습니다."),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "C002", "지원하지 않는 HTTP 메서드입니다."),
	INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "C003", "서버 오류가 발생했습니다."),

	// 회원
	DUPLICATE_EMAIL(HttpStatus.CONFLICT, "M001", "이미 사용 중인 이메일입니다."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "M002", "회원을 찾을 수 없습니다."),

	// 영화
	MOVIE_NOT_FOUND(HttpStatus.NOT_FOUND, "V001", "영화를 찾을 수 없습니다."),
	TMDB_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "V002", "영화 정보 서비스에 일시적으로 연결할 수 없습니다."),
	TMDB_REQUEST_FAILED(HttpStatus.BAD_GATEWAY, "V003", "영화 정보를 가져오는 데 실패했습니다."),

	// 리뷰
	REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "R001", "리뷰를 찾을 수 없습니다."),
	DUPLICATE_REVIEW(HttpStatus.CONFLICT, "R002", "이미 이 영화에 리뷰를 작성했습니다."),
	REVIEW_ACCESS_DENIED(HttpStatus.FORBIDDEN, "R003", "본인이 작성한 리뷰만 수정하거나 삭제할 수 있습니다."),

	// 인증
	LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "A001", "이메일 또는 비밀번호가 올바르지 않습니다."),
	INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "A002", "유효하지 않은 토큰입니다."),
	EXPIRED_TOKEN(HttpStatus.UNAUTHORIZED, "A003", "만료된 토큰입니다."),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "A004", "인증이 필요합니다."),
	FORBIDDEN(HttpStatus.FORBIDDEN, "A005", "권한이 없습니다.");

	private final HttpStatus status;
	private final String code;
	private final String message;

	ErrorCode(HttpStatus status, String code, String message) {
		this.status = status;
		this.code = code;
		this.message = message;
	}
}
