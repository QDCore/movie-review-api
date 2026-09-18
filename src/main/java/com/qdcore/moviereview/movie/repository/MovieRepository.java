package com.qdcore.moviereview.movie.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.qdcore.moviereview.movie.domain.Movie;

public interface MovieRepository extends JpaRepository<Movie, Long> {

	Optional<Movie> findByTmdbId(Long tmdbId);
}
