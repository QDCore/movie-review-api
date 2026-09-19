package com.qdcore.moviereview.movie;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.movie.client.dto.TmdbMovieSummary;
import com.qdcore.moviereview.movie.client.dto.TmdbSearchResponse;
import com.qdcore.moviereview.movie.domain.Movie;
import com.qdcore.moviereview.review.domain.Review;
import com.qdcore.moviereview.review.dto.ReviewCreateRequest;
import com.qdcore.moviereview.support.ApiTestSupport;

@DisplayName("영화 캐시 동작 통합 테스트")
class MovieCacheTest extends ApiTestSupport {

	private static final long MATRIX = 603L;

	private Movie movie;
	private Member moon;

	@BeforeEach
	void setUpFixtures() {
		movie = saveMovie(MATRIX, "매트릭스");
		moon = saveMember("moon@example.com", "문성균");
	}

	@Test
	@DisplayName("같은 검색어는 두 번째부터 TMDB 를 호출하지 않는다")
	void searchResultIsCached() throws Exception {
		given(tmdbClient.searchMovies(anyString(), anyInt()))
				.willReturn(new TmdbSearchResponse(1, List.of(
						new TmdbMovieSummary(MATRIX, "매트릭스", "The Matrix", "가상현실",
								"/matrix.jpg", "1999-03-31", 8.2, 100)), 1, 1));

		mockMvc.perform(get("/api/movies").param("query", "매트릭스")).andExpect(status().isOk());
		mockMvc.perform(get("/api/movies").param("query", "매트릭스")).andExpect(status().isOk());
		mockMvc.perform(get("/api/movies").param("query", "매트릭스")).andExpect(status().isOk());

		then(tmdbClient).should(times(1)).searchMovies("매트릭스", 1);
	}

	@Test
	@DisplayName("검색어나 페이지가 다르면 별개의 캐시를 쓴다")
	void differentQueryUsesDifferentCacheKey() throws Exception {
		given(tmdbClient.searchMovies(anyString(), anyInt()))
				.willReturn(new TmdbSearchResponse(1, List.of(), 1, 0));

		mockMvc.perform(get("/api/movies").param("query", "매트릭스")).andExpect(status().isOk());
		mockMvc.perform(get("/api/movies").param("query", "인셉션")).andExpect(status().isOk());
		mockMvc.perform(get("/api/movies").param("query", "매트릭스").param("page", "1"))
				.andExpect(status().isOk());

		then(tmdbClient).should(times(1)).searchMovies("매트릭스", 1);
		then(tmdbClient).should(times(1)).searchMovies("인셉션", 1);
		then(tmdbClient).should(times(1)).searchMovies("매트릭스", 2);
	}

	@Test
	@DisplayName("영화 상세는 캐시되어, DB 를 직접 바꿔도 응답이 그대로다")
	void movieDetailIsCached() throws Exception {
		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reviewCount").value(0));

		// 서비스를 거치지 않고 DB 에만 리뷰를 넣는다. 캐시는 이 변화를 모른다.
		reviewRepository.save(Review.create(movie, moon, 10, "직접 넣은 리뷰"));

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reviewCount").value(0));

		// 캐시를 비우면 최신 값이 보인다.
		clearCaches();

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reviewCount").value(1));
	}

	@Test
	@DisplayName("리뷰를 작성하면 영화 상세 캐시가 무효화된다")
	void cacheIsEvictedWhenReviewCreated() throws Exception {
		String token = loginAndGetToken("moon@example.com");

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(jsonPath("$.reviewCount").value(0))
				.andExpect(jsonPath("$.averageRating").value(0.0));

		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", MATRIX)
						.header(HttpHeaders.AUTHORIZATION, bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new ReviewCreateRequest(8, "재밌게 봤습니다."))))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reviewCount").value(1))
				.andExpect(jsonPath("$.averageRating").value(8.0));
	}

	@Test
	@DisplayName("리뷰를 수정하면 영화 상세 캐시가 무효화된다")
	void cacheIsEvictedWhenReviewUpdated() throws Exception {
		String token = loginAndGetToken("moon@example.com");
		Review review = reviewRepository.save(Review.create(movie, moon, 4, "별로였습니다."));

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(jsonPath("$.averageRating").value(4.0));

		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
						.put("/api/reviews/{reviewId}", review.getId())
						.header(HttpHeaders.AUTHORIZATION, bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new com.qdcore.moviereview.review.dto.ReviewUpdateRequest(10, "다시 보니 좋았습니다."))))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(jsonPath("$.averageRating").value(10.0));
	}

	@Test
	@DisplayName("리뷰를 삭제하면 영화 상세 캐시가 무효화된다")
	void cacheIsEvictedWhenReviewDeleted() throws Exception {
		String token = loginAndGetToken("moon@example.com");
		Review review = reviewRepository.save(Review.create(movie, moon, 9, "좋았습니다."));

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(jsonPath("$.reviewCount").value(1));

		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
						.delete("/api/reviews/{reviewId}", review.getId())
						.header(HttpHeaders.AUTHORIZATION, bearer(token)))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(jsonPath("$.reviewCount").value(0));
	}

	@Test
	@DisplayName("한 영화의 캐시를 지워도 다른 영화의 캐시는 남는다")
	void evictionIsScopedToOneMovie() throws Exception {
		Movie inception = saveMovie(27205L, "인셉션");
		String token = loginAndGetToken("moon@example.com");

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(jsonPath("$.reviewCount").value(0));
		mockMvc.perform(get("/api/movies/{tmdbId}", inception.getTmdbId()))
				.andExpect(jsonPath("$.reviewCount").value(0));

		// 매트릭스에만 리뷰를 단다 → 매트릭스 캐시만 지워져야 한다.
		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", MATRIX)
						.header(HttpHeaders.AUTHORIZATION, bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new ReviewCreateRequest(7, "좋네요."))))
				.andExpect(status().isCreated());

		// 인셉션에도 DB 로만 리뷰를 넣어본다. 캐시가 살아있다면 0 이 유지된다.
		reviewRepository.save(Review.create(inception, moon, 10, "직접 넣은 리뷰"));

		mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
				.andExpect(jsonPath("$.reviewCount").value(1));
		mockMvc.perform(get("/api/movies/{tmdbId}", inception.getTmdbId()))
				.andExpect(jsonPath("$.reviewCount").value(0));
	}
}
