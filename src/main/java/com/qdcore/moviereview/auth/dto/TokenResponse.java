package com.qdcore.moviereview.auth.dto;

public record TokenResponse(
		String tokenType,
		String accessToken,
		long expiresIn
) {

	public static TokenResponse of(String accessToken, long expiresIn) {
		return new TokenResponse("Bearer", accessToken, expiresIn);
	}
}
