package com.qdcore.moviereview.movie.dto;

import java.time.LocalDate;

import com.qdcore.moviereview.movie.domain.Movie;

public record MovieDetailResponse(
		Long tmdbId,
		String title,
		String originalTitle,
		String overview,
		String posterUrl,
		LocalDate releaseDate,
		Integer runtime,
		double tmdbRating,
		double averageRating,
		long reviewCount
) {

	public static MovieDetailResponse of(Movie movie, String posterUrl,
			double averageRating, long reviewCount) {
		return new MovieDetailResponse(
				movie.getTmdbId(),
				movie.getTitle(),
				movie.getOriginalTitle(),
				movie.getOverview(),
				posterUrl,
				movie.getReleaseDate(),
				movie.getRuntime(),
				movie.getVoteAverage(),
				averageRating,
				reviewCount
		);
	}
}
