package com.qdcore.moviereview.movie.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.qdcore.moviereview.global.dto.PageResponse;
import com.qdcore.moviereview.movie.dto.MovieDetailResponse;
import com.qdcore.moviereview.movie.dto.MovieSummaryResponse;
import com.qdcore.moviereview.movie.dto.PopularMovieResponse;
import com.qdcore.moviereview.movie.service.MoviePopularityService;
import com.qdcore.moviereview.movie.service.MovieService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
public class MovieController {

	private final MovieService movieService;
	private final MoviePopularityService moviePopularityService;

	@GetMapping
	public ResponseEntity<PageResponse<MovieSummaryResponse>> search(
			@RequestParam @NotBlank(message = "검색어는 필수입니다.")
			@Size(max = 100, message = "검색어는 100자를 넘을 수 없습니다.") String query,

			@RequestParam(defaultValue = "0")
			@Min(value = 0, message = "페이지는 0 이상이어야 합니다.")
			@Max(value = 499, message = "TMDB 는 500 페이지까지만 제공합니다.") int page
	) {
		return ResponseEntity.ok(movieService.search(query, page));
	}

	@GetMapping("/popular")
	public ResponseEntity<List<PopularMovieResponse>> findPopular(
			@RequestParam(defaultValue = "10")
			@Min(value = 1, message = "limit 은 1 이상이어야 합니다.")
			@Max(value = 50, message = "limit 은 50 이하여야 합니다.") int limit
	) {
		return ResponseEntity.ok(movieService.findPopular(limit));
	}

	@GetMapping("/{tmdbId}")
	public ResponseEntity<MovieDetailResponse> findOne(@PathVariable long tmdbId) {
		MovieDetailResponse response = movieService.findDetail(tmdbId);

		// 조회가 성공한 뒤에 집계한다.
		// @Cacheable 이 붙은 findDetail 안에 넣으면 캐시가 적중했을 때 집계가 누락된다.
		moviePopularityService.increaseViewCount(tmdbId);

		return ResponseEntity.ok(response);
	}
}
