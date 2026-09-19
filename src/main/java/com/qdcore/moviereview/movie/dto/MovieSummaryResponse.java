package com.qdcore.moviereview.movie.dto;

import java.time.LocalDate;

import com.qdcore.moviereview.movie.client.dto.TmdbMovieSummary;
import com.qdcore.moviereview.movie.client.dto.TmdbValues;

public record MovieSummaryResponse(
		Long tmdbId,
		String title,
		String originalTitle,
		String overview,
		String posterUrl,
		LocalDate releaseDate,
		double tmdbRating
) {

	public static MovieSummaryResponse of(TmdbMovieSummary summary, String posterUrl) {
		return new MovieSummaryResponse(
				summary.id(),
				summary.title(),
				TmdbValues.blankToNull(summary.originalTitle()),
				TmdbValues.blankToNull(summary.overview()),
				posterUrl,
				TmdbValues.toLocalDate(summary.releaseDate()),
				TmdbValues.orZero(summary.voteAverage())
		);
	}
}
