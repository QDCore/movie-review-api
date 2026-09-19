package com.qdcore.moviereview.movie.dto;

import java.time.LocalDate;

import com.qdcore.moviereview.movie.domain.Movie;

public record PopularMovieResponse(
		int rank,
		Long tmdbId,
		String title,
		String posterUrl,
		LocalDate releaseDate,
		long viewCount
) {

	public static PopularMovieResponse of(int rank, Movie movie, String posterUrl, long viewCount) {
		return new PopularMovieResponse(
				rank,
				movie.getTmdbId(),
				movie.getTitle(),
				posterUrl,
				movie.getReleaseDate(),
				viewCount
		);
	}
}
