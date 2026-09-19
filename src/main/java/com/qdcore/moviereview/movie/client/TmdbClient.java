package com.qdcore.moviereview.movie.client;

import java.util.function.Supplier;

import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.movie.client.dto.TmdbMovieDetail;
import com.qdcore.moviereview.movie.client.dto.TmdbSearchResponse;
import com.qdcore.moviereview.movie.config.TmdbProperties;

import lombok.extern.slf4j.Slf4j;

/**
 * TMDB 와 통신하는 유일한 통로.
 * 외부 API 의 오류를 우리 서비스의 ErrorCode 로 번역해서 던진다.
 */
@Slf4j
@Component
public class TmdbClient {

	private final RestClient restClient;
	private final String language;

	public TmdbClient(RestClient tmdbRestClient, TmdbProperties properties) {
		this.restClient = tmdbRestClient;
		this.language = properties.language();
	}

	public TmdbSearchResponse searchMovies(String query, int page) {
		return execute(() -> restClient.get()
				.uri(uriBuilder -> uriBuilder
						.path("/search/movie")
						.queryParam("query", query)
						.queryParam("language", language)
						.queryParam("page", page)
						.queryParam("include_adult", false)
						.build())
				.retrieve()
				.onStatus(HttpStatusCode::isError, (request, response) -> {
					throw new BusinessException(ErrorCode.TMDB_REQUEST_FAILED);
				})
				.body(TmdbSearchResponse.class));
	}

	public TmdbMovieDetail findMovieDetail(long tmdbId) {
		return execute(() -> restClient.get()
				.uri(uriBuilder -> uriBuilder
						.path("/movie/{tmdbId}")
						.queryParam("language", language)
						.build(tmdbId))
				.retrieve()
				.onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
					throw new BusinessException(ErrorCode.MOVIE_NOT_FOUND);
				})
				.onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
					throw new BusinessException(ErrorCode.TMDB_REQUEST_FAILED);
				})
				.body(TmdbMovieDetail.class));
	}

	/** 네트워크 장애(연결 실패, 타임아웃)를 503 으로 변환한다. */
	private <T> T execute(Supplier<T> call) {
		try {
			return call.get();
		} catch (ResourceAccessException e) {
			log.error("TMDB 연결 실패: {}", e.getMessage());
			throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE);
		}
	}
}
