package com.qdcore.moviereview.movie.client.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TmdbMovieDetail(
		Long id,
		String title,
		String originalTitle,
		String overview,
		String posterPath,
		String releaseDate,
		Integer runtime,
		Double voteAverage,
		Integer voteCount
) {
}
