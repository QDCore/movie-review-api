package com.qdcore.moviereview.movie.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.qdcore.moviereview.global.config.CacheConfig;
import com.qdcore.moviereview.global.dto.PageResponse;
import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.movie.client.TmdbClient;
import com.qdcore.moviereview.movie.client.dto.TmdbMovieDetail;
import com.qdcore.moviereview.movie.client.dto.TmdbSearchResponse;
import com.qdcore.moviereview.movie.client.dto.TmdbValues;
import com.qdcore.moviereview.movie.config.TmdbProperties;
import com.qdcore.moviereview.movie.domain.Movie;
import com.qdcore.moviereview.movie.dto.MovieDetailResponse;
import com.qdcore.moviereview.movie.dto.MovieSummaryResponse;
import com.qdcore.moviereview.movie.dto.PopularMovieResponse;
import com.qdcore.moviereview.movie.service.MoviePopularityService.PopularEntry;
import com.qdcore.moviereview.movie.repository.MovieRepository;
import com.qdcore.moviereview.review.repository.ReviewRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MovieService {

	/** TMDB 검색은 한 페이지에 20건 고정이다. */
	private static final int TMDB_PAGE_SIZE = 20;

	private final TmdbClient tmdbClient;
	private final TmdbProperties tmdbProperties;
	private final MovieRepository movieRepository;
	private final ReviewRepository reviewRepository;
	private final MoviePopularityService moviePopularityService;

	/**
	 * 영화 검색. 결과를 DB 에 저장하지는 않는다.
	 * 우리 API 는 page 를 0부터 세고, TMDB 는 1부터 세므로 여기서 변환한다.
	 */
	@Cacheable(cacheNames = CacheConfig.MOVIE_SEARCH, key = "#query + ':' + #page")
	public PageResponse<MovieSummaryResponse> search(String query, int page) {
		TmdbSearchResponse response = tmdbClient.searchMovies(query, page + 1);

		List<MovieSummaryResponse> content = response.safeResults().stream()
				.map(summary -> MovieSummaryResponse.of(
						summary, tmdbProperties.toPosterUrl(summary.posterPath())))
				.toList();

		return PageResponse.of(content, page, TMDB_PAGE_SIZE,
				response.totalResults(), response.totalPages());
	}

	/**
	 * 조회수 상위 영화 목록.
	 * 순위는 Redis 에서, 영화 정보는 DB 에서 가져와 합친다.
	 */
	public List<PopularMovieResponse> findPopular(int limit) {
		List<PopularEntry> ranking = moviePopularityService.findTop(limit);

		if (ranking.isEmpty()) {
			return List.of();
		}

		Map<Long, Movie> movies = movieRepository
				.findByTmdbIdIn(ranking.stream().map(PopularEntry::tmdbId).toList())
				.stream()
				.collect(Collectors.toMap(Movie::getTmdbId, Function.identity()));

		List<PopularMovieResponse> result = new ArrayList<>();
		int rank = 1;

		for (PopularEntry entry : ranking) {
			Movie movie = movies.get(entry.tmdbId());
			if (movie == null) {
				continue;
			}
			result.add(PopularMovieResponse.of(
					rank++, movie, tmdbProperties.toPosterUrl(movie.getPosterPath()), entry.viewCount()));
		}

		return result;
	}

	@Transactional
	@Cacheable(cacheNames = CacheConfig.MOVIE_DETAIL, key = "#tmdbId")
	public MovieDetailResponse findDetail(long tmdbId) {
		Movie movie = getOrFetch(tmdbId);

		return MovieDetailResponse.of(
				movie,
				tmdbProperties.toPosterUrl(movie.getPosterPath()),
				reviewRepository.findAverageRatingByMovieId(movie.getId()),
				reviewRepository.countByMovieId(movie.getId())
		);
	}

	/**
	 * DB 에 있으면 그대로 쓰고, 없으면 TMDB 에서 받아와 저장한다.
	 * 리뷰를 달려면 영화 레코드가 반드시 있어야 하므로 리뷰 작성 시에도 호출된다.
	 */
	@Transactional
	public Movie getOrFetch(long tmdbId) {
		return movieRepository.findByTmdbId(tmdbId)
				.orElseGet(() -> fetchAndSave(tmdbId));
	}

	private Movie fetchAndSave(long tmdbId) {
		TmdbMovieDetail detail = tmdbClient.findMovieDetail(tmdbId);

		if (detail == null || detail.id() == null) {
			throw new BusinessException(ErrorCode.MOVIE_NOT_FOUND);
		}

		Movie movie = Movie.builder()
				.tmdbId(detail.id())
				.title(detail.title())
				.originalTitle(TmdbValues.blankToNull(detail.originalTitle()))
				.overview(TmdbValues.blankToNull(detail.overview()))
				.posterPath(TmdbValues.blankToNull(detail.posterPath()))
				.releaseDate(TmdbValues.toLocalDate(detail.releaseDate()))
				.runtime(detail.runtime())
				.voteAverage(TmdbValues.orZero(detail.voteAverage()))
				.build();

		try {
			return movieRepository.saveAndFlush(movie);
		} catch (DataIntegrityViolationException e) {
			// 같은 영화를 동시에 요청하면 한쪽이 유니크 제약에 걸린다. 이미 저장된 것을 쓰면 된다.
			log.info("영화 동시 저장 충돌, 기존 레코드 사용: tmdbId={}", tmdbId);
			return movieRepository.findByTmdbId(tmdbId)
					.orElseThrow(() -> new BusinessException(ErrorCode.MOVIE_NOT_FOUND));
		}
	}
}
