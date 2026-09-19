package com.qdcore.moviereview.movie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.movie.client.dto.TmdbMovieDetail;
import com.qdcore.moviereview.movie.client.dto.TmdbMovieSummary;
import com.qdcore.moviereview.movie.client.dto.TmdbSearchResponse;
import com.qdcore.moviereview.movie.domain.Movie;
import com.qdcore.moviereview.movie.service.MoviePopularityService;
import com.qdcore.moviereview.support.ApiTestSupport;

@DisplayName("영화 검색 / 상세 API 통합 테스트")
class MovieApiTest extends ApiTestSupport {

	private static final long INCEPTION = 27205L;

	private TmdbMovieSummary inceptionSummary() {
		return new TmdbMovieSummary(
				INCEPTION, "인셉션", "Inception", "타인의 꿈에 들어가 생각을 훔치는 특수 보안요원 코브.",
				"/poster.jpg", "2010-07-15", 8.4, 40193);
	}

	private TmdbMovieDetail inceptionDetail() {
		return new TmdbMovieDetail(
				INCEPTION, "인셉션", "Inception", "타인의 꿈에 들어가 생각을 훔치는 특수 보안요원 코브.",
				"/poster.jpg", "2010-07-15", 148, 8.4, 40193);
	}

	// --- 검색 ---

	@Test
	@DisplayName("검색 결과를 우리 응답 형식으로 변환해 반환한다")
	void searchMovies() throws Exception {
		given(tmdbClient.searchMovies("인셉션", 1))
				.willReturn(new TmdbSearchResponse(1, List.of(inceptionSummary()), 1, 12));

		mockMvc.perform(get("/api/movies").param("query", "인셉션"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].tmdbId").value(INCEPTION))
				.andExpect(jsonPath("$.content[0].title").value("인셉션"))
				.andExpect(jsonPath("$.content[0].originalTitle").value("Inception"))
				.andExpect(jsonPath("$.content[0].releaseDate").value("2010-07-15"))
				.andExpect(jsonPath("$.content[0].tmdbRating").value(8.4))
				.andExpect(jsonPath("$.totalElements").value(12));
	}

	@Test
	@DisplayName("포스터 경로가 전체 이미지 URL 로 조립된다")
	void posterPathBecomesFullUrl() throws Exception {
		given(tmdbClient.searchMovies("인셉션", 1))
				.willReturn(new TmdbSearchResponse(1, List.of(inceptionSummary()), 1, 1));

		mockMvc.perform(get("/api/movies").param("query", "인셉션"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].posterUrl")
						.value("https://image.tmdb.org/t/p/w500/poster.jpg"));
	}

	@Test
	@DisplayName("우리 API 의 page 0 이 TMDB 의 page 1 로 변환된다")
	void pageNumberIsConvertedToTmdbConvention() throws Exception {
		given(tmdbClient.searchMovies("인셉션", 3))
				.willReturn(new TmdbSearchResponse(3, List.of(), 5, 100));

		mockMvc.perform(get("/api/movies").param("query", "인셉션").param("page", "2"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page").value(2));

		then(tmdbClient).should().searchMovies("인셉션", 3);
	}

	@Test
	@DisplayName("개봉일과 포스터가 비어 있는 미개봉작도 500 없이 처리한다")
	void handlesMissingFieldsFromTmdb() throws Exception {
		TmdbMovieSummary unreleased = new TmdbMovieSummary(
				1647338L, "Untitled", "", "", null, "", null, null);

		given(tmdbClient.searchMovies("untitled", 1))
				.willReturn(new TmdbSearchResponse(1, List.of(unreleased), 1, 1));

		mockMvc.perform(get("/api/movies").param("query", "untitled"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].tmdbId").value(1647338L))
				.andExpect(jsonPath("$.content[0].releaseDate").doesNotExist())
				.andExpect(jsonPath("$.content[0].posterUrl").doesNotExist())
				.andExpect(jsonPath("$.content[0].overview").doesNotExist())
				.andExpect(jsonPath("$.content[0].tmdbRating").value(0.0));
	}

	@Test
	@DisplayName("검색어를 보내지 않으면 400 을 반환한다")
	void searchWithoutQuery() throws Exception {
		mockMvc.perform(get("/api/movies"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"));
	}

	@Test
	@DisplayName("검색어가 공백뿐이면 400 을 반환한다")
	void searchWithBlankQuery() throws Exception {
		mockMvc.perform(get("/api/movies").param("query", "   "))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"));
	}

	@Test
	@DisplayName("page 가 음수면 400 을 반환한다")
	void searchWithNegativePage() throws Exception {
		mockMvc.perform(get("/api/movies").param("query", "인셉션").param("page", "-1"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"));
	}

	@Test
	@DisplayName("page 가 숫자가 아니면 400 을 반환한다")
	void searchWithNonNumericPage() throws Exception {
		mockMvc.perform(get("/api/movies").param("query", "인셉션").param("page", "abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"));
	}

	@Test
	@DisplayName("TMDB 에 연결할 수 없으면 503 V002 를 반환한다")
	void tmdbUnavailable() throws Exception {
		willThrow(new BusinessException(ErrorCode.TMDB_UNAVAILABLE))
				.given(tmdbClient).searchMovies("인셉션", 1);

		mockMvc.perform(get("/api/movies").param("query", "인셉션"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("V002"));
	}

	// --- 상세 ---

	@Test
	@DisplayName("DB 에 없는 영화는 TMDB 에서 받아와 저장한 뒤 반환한다")
	void fetchesAndStoresUnknownMovie() throws Exception {
		given(tmdbClient.findMovieDetail(INCEPTION)).willReturn(inceptionDetail());

		mockMvc.perform(get("/api/movies/{tmdbId}", INCEPTION))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tmdbId").value(INCEPTION))
				.andExpect(jsonPath("$.title").value("인셉션"))
				.andExpect(jsonPath("$.runtime").value(148))
				.andExpect(jsonPath("$.tmdbRating").value(8.4));

		Movie saved = movieRepository.findByTmdbId(INCEPTION).orElseThrow();
		assertThat(saved.getTitle()).isEqualTo("인셉션");
		assertThat(saved.getRuntime()).isEqualTo(148);
	}

	@Test
	@DisplayName("두 번째 조회부터는 DB 를 쓰므로 TMDB 를 다시 호출하지 않는다")
	void secondRequestDoesNotCallTmdb() throws Exception {
		given(tmdbClient.findMovieDetail(INCEPTION)).willReturn(inceptionDetail());

		mockMvc.perform(get("/api/movies/{tmdbId}", INCEPTION)).andExpect(status().isOk());
		mockMvc.perform(get("/api/movies/{tmdbId}", INCEPTION)).andExpect(status().isOk());
		mockMvc.perform(get("/api/movies/{tmdbId}", INCEPTION)).andExpect(status().isOk());

		then(tmdbClient).should(times(1)).findMovieDetail(INCEPTION);
		assertThat(movieRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("TMDB 에도 없는 영화는 404 V001 을 반환한다")
	void unknownMovieReturnsNotFound() throws Exception {
		willThrow(new BusinessException(ErrorCode.MOVIE_NOT_FOUND))
				.given(tmdbClient).findMovieDetail(999999L);

		mockMvc.perform(get("/api/movies/{tmdbId}", 999999L))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("V001"));
	}

	@Test
	@DisplayName("상세 응답에 우리 회원들의 평균 평점과 리뷰 수가 담긴다")
	void detailIncludesOurOwnRatingStats() throws Exception {
		Movie movie = saveMovie(INCEPTION, "인셉션");
		var moon = saveMember("moon@example.com", "문성균");
		var other = saveMember("other@example.com", "다른회원");
		reviewRepository.save(com.qdcore.moviereview.review.domain.Review.create(movie, moon, 10, "최고"));
		reviewRepository.save(com.qdcore.moviereview.review.domain.Review.create(movie, other, 6, "보통"));

		mockMvc.perform(get("/api/movies/{tmdbId}", INCEPTION))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reviewCount").value(2))
				.andExpect(jsonPath("$.averageRating").value(8.0));
	}

	// --- 인기 영화 ---

	@Test
	@DisplayName("조회수 순위를 영화 정보와 합쳐 순위대로 반환한다")
	void popularMoviesAreRankedByViewCount() throws Exception {
		saveMovie(INCEPTION, "인셉션");
		saveMovie(603L, "매트릭스");

		given(moviePopularityService.findTop(10)).willReturn(List.of(
				new MoviePopularityService.PopularEntry(603L, 120),
				new MoviePopularityService.PopularEntry(INCEPTION, 45)));

		mockMvc.perform(get("/api/movies/popular"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].rank").value(1))
				.andExpect(jsonPath("$[0].title").value("매트릭스"))
				.andExpect(jsonPath("$[0].viewCount").value(120))
				.andExpect(jsonPath("$[1].rank").value(2))
				.andExpect(jsonPath("$[1].title").value("인셉션"))
				.andExpect(jsonPath("$[1].viewCount").value(45));
	}

	@Test
	@DisplayName("집계 데이터가 없으면 빈 배열을 반환한다")
	void popularMoviesEmptyWhenNoData() throws Exception {
		given(moviePopularityService.findTop(10)).willReturn(List.of());

		mockMvc.perform(get("/api/movies/popular"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isEmpty());
	}

	@Test
	@DisplayName("순위에 있지만 DB 에 없는 영화는 건너뛴다")
	void popularMoviesSkipUnknownMovies() throws Exception {
		saveMovie(INCEPTION, "인셉션");

		given(moviePopularityService.findTop(10)).willReturn(List.of(
				new MoviePopularityService.PopularEntry(999999L, 500),
				new MoviePopularityService.PopularEntry(INCEPTION, 45)));

		mockMvc.perform(get("/api/movies/popular"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].rank").value(1))
				.andExpect(jsonPath("$[0].title").value("인셉션"));
	}

	@Test
	@DisplayName("limit 이 허용 범위를 벗어나면 400 을 반환한다")
	void popularMoviesRejectsInvalidLimit() throws Exception {
		mockMvc.perform(get("/api/movies/popular").param("limit", "0"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"));

		mockMvc.perform(get("/api/movies/popular").param("limit", "51"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"));
	}

	@Test
	@DisplayName("영화 상세를 조회하면 조회수가 집계된다")
	void detailRequestIncreasesViewCount() throws Exception {
		saveMovie(INCEPTION, "인셉션");

		mockMvc.perform(get("/api/movies/{tmdbId}", INCEPTION))
				.andExpect(status().isOk());

		then(moviePopularityService).should().increaseViewCount(INCEPTION);
	}

	@Test
	@DisplayName("존재하지 않는 영화 조회는 조회수로 집계하지 않는다")
	void failedDetailRequestDoesNotCount() throws Exception {
		willThrow(new BusinessException(ErrorCode.MOVIE_NOT_FOUND))
				.given(tmdbClient).findMovieDetail(999999L);

		mockMvc.perform(get("/api/movies/{tmdbId}", 999999L))
				.andExpect(status().isNotFound());

		then(moviePopularityService).should(org.mockito.Mockito.never()).increaseViewCount(999999L);
	}

	@Test
	@DisplayName("리뷰가 없으면 평균 평점은 0 이다")
	void averageRatingIsZeroWhenNoReviews() throws Exception {
		saveMovie(INCEPTION, "인셉션");

		mockMvc.perform(get("/api/movies/{tmdbId}", INCEPTION))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reviewCount").value(0))
				.andExpect(jsonPath("$.averageRating").value(0.0));
	}
}
