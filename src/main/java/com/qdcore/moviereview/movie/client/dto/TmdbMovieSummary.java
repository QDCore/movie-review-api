package com.qdcore.moviereview.movie.client.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * TMDB 검색 결과 한 건.
 * releaseDate 는 미개봉작의 경우 빈 문자열("")로 오므로 String 으로 받고,
 * LocalDate 변환은 TmdbValues 에서 안전하게 처리한다.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TmdbMovieSummary(
		Long id,
		String title,
		String originalTitle,
		String overview,
		String posterPath,
		String releaseDate,
		Double voteAverage,
		Integer voteCount
) {
}
