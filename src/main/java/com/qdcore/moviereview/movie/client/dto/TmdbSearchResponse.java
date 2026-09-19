package com.qdcore.moviereview.movie.client.dto;

import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TmdbSearchResponse(
		int page,
		List<TmdbMovieSummary> results,
		int totalPages,
		long totalResults
) {

	public List<TmdbMovieSummary> safeResults() {
		return results == null ? List.of() : results;
	}
}
