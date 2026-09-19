package com.qdcore.moviereview.movie.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties(prefix = "tmdb")
public record TmdbProperties(

		@NotBlank
		String baseUrl,

		@NotBlank(message = "환경변수 TMDB_ACCESS_TOKEN 이 설정되지 않았습니다.")
		String accessToken,

		@NotBlank
		String language,

		@NotBlank
		String imageBaseUrl,

		@NotNull
		Duration connectTimeout,

		@NotNull
		Duration readTimeout
) {

	/** 포스터 경로(/abc.jpg)를 실제 이미지 URL 로 바꾼다. 경로가 없으면 null. */
	public String toPosterUrl(String posterPath) {
		return posterPath == null || posterPath.isBlank() ? null : imageBaseUrl + posterPath;
	}
}
