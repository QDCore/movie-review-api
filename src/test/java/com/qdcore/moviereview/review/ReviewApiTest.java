package com.qdcore.moviereview.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.movie.domain.Movie;
import com.qdcore.moviereview.review.domain.Review;
import com.qdcore.moviereview.review.dto.ReviewCreateRequest;
import com.qdcore.moviereview.review.dto.ReviewUpdateRequest;
import com.qdcore.moviereview.support.ApiTestSupport;

@DisplayName("리뷰 CRUD API 통합 테스트")
class ReviewApiTest extends ApiTestSupport {

	private Movie movie;
	private Member owner;
	private Member stranger;
	private String ownerToken;
	private String strangerToken;

	@BeforeEach
	void setUpFixtures() throws Exception {
		movie = saveMovie(603L, "매트릭스");
		owner = saveMember("owner@example.com", "리뷰작성자");
		stranger = saveMember("stranger@example.com", "다른회원");
		ownerToken = loginAndGetToken("owner@example.com");
		strangerToken = loginAndGetToken("stranger@example.com");
	}

	private ReviewCreateRequest createRequest() {
		return new ReviewCreateRequest(9, "인생 영화입니다.");
	}

	private Review persistReview(Member member, int rating, String content) {
		return reviewRepository.save(Review.create(movie, member, rating, content));
	}

	// --- 작성 ---

	@Test
	@DisplayName("로그인한 회원은 리뷰를 작성할 수 있다")
	void createReview() throws Exception {
		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(createRequest())))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.rating").value(9))
				.andExpect(jsonPath("$.content").value("인생 영화입니다."))
				.andExpect(jsonPath("$.nickname").value("리뷰작성자"))
				.andExpect(jsonPath("$.tmdbId").value(movie.getTmdbId()));

		assertThat(reviewRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("토큰 없이 리뷰를 작성하면 401 을 반환한다")
	void createReviewWithoutToken() throws Exception {
		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(createRequest())))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("A004"));

		assertThat(reviewRepository.count()).isZero();
	}

	@Test
	@DisplayName("같은 영화에 두 번 리뷰를 쓰면 409 R002 를 반환한다")
	void createDuplicateReview() throws Exception {
		persistReview(owner, 9, "첫 리뷰");

		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(createRequest())))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("R002"));
	}

	@Test
	@DisplayName("다른 회원은 같은 영화에 리뷰를 남길 수 있다")
	void differentMembersCanReviewSameMovie() throws Exception {
		persistReview(owner, 9, "작성자 리뷰");

		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.header(HttpHeaders.AUTHORIZATION, bearer(strangerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new ReviewCreateRequest(7, "다른 회원 리뷰"))))
				.andExpect(status().isCreated());

		assertThat(reviewRepository.count()).isEqualTo(2);
	}

	@Test
	@DisplayName("TMDB 에도 없는 영화에 리뷰를 쓰면 404 V001 을 반환한다")
	void createReviewOnMissingMovie() throws Exception {
		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", 999999L)
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(createRequest())))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("V001"));
	}

	@Test
	@DisplayName("평점이 10 을 넘으면 400 을 반환한다")
	void createReviewWithRatingOutOfRange() throws Exception {
		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new ReviewCreateRequest(11, "너무 높은 평점"))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"))
				.andExpect(jsonPath("$.errors[0].field").value("rating"));
	}

	@Test
	@DisplayName("평점을 아예 보내지 않으면 필수 항목 누락으로 400 을 반환한다")
	void createReviewWithoutRating() throws Exception {
		String bodyWithoutRating = json(new ReviewUpdateRequest(null, "평점 없는 리뷰"))
				.replaceFirst("\"rating\":null,", "");

		mockMvc.perform(post("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(bodyWithoutRating))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("rating"))
				.andExpect(jsonPath("$.errors[0].reason").value("평점은 필수입니다."));
	}

	// --- 목록 ---

	@Test
	@DisplayName("리뷰 목록은 로그인 없이도 조회할 수 있다")
	void listReviewsWithoutToken() throws Exception {
		persistReview(owner, 9, "작성자 리뷰");
		persistReview(stranger, 7, "다른 회원 리뷰");

		mockMvc.perform(get("/api/movies/{tmdbId}/reviews", movie.getTmdbId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.first").value(true))
				.andExpect(jsonPath("$.last").value(true));
	}

	@Test
	@DisplayName("page 와 size 로 페이징된다")
	void listReviewsWithPaging() throws Exception {
		persistReview(owner, 9, "작성자 리뷰");
		persistReview(stranger, 7, "다른 회원 리뷰");

		mockMvc.perform(get("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.param("page", "0")
						.param("size", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.totalPages").value(2))
				.andExpect(jsonPath("$.last").value(false));
	}

	@Test
	@DisplayName("sort 파라미터로 평점 높은 순 정렬이 가능하다")
	void listReviewsSortedByRating() throws Exception {
		persistReview(owner, 6, "낮은 평점");
		persistReview(stranger, 10, "높은 평점");

		mockMvc.perform(get("/api/movies/{tmdbId}/reviews", movie.getTmdbId())
						.param("sort", "rating,desc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].rating").value(10))
				.andExpect(jsonPath("$.content[1].rating").value(6));
	}

	@Test
	@DisplayName("우리 DB 에 없는 영화의 리뷰 목록은 빈 페이지를 반환한다")
	void listReviewsOfUnknownMovie() throws Exception {
		mockMvc.perform(get("/api/movies/{tmdbId}/reviews", 999999L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").isEmpty())
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	// --- 수정 ---

	@Test
	@DisplayName("작성자는 자신의 리뷰를 수정할 수 있고 updatedAt 이 갱신된다")
	void updateOwnReview() throws Exception {
		Review review = persistReview(owner, 9, "수정 전");

		mockMvc.perform(put("/api/reviews/{reviewId}", review.getId())
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new ReviewUpdateRequest(10, "수정 후"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rating").value(10))
				.andExpect(jsonPath("$.content").value("수정 후"));

		Review updated = reviewRepository.findById(review.getId()).orElseThrow();
		assertThat(updated.getContent()).isEqualTo("수정 후");
		assertThat(updated.getUpdatedAt()).isAfter(updated.getCreatedAt());
	}

	@Test
	@DisplayName("남의 리뷰는 수정할 수 없다 - 403 R003")
	void cannotUpdateOthersReview() throws Exception {
		Review review = persistReview(owner, 9, "작성자 리뷰");

		mockMvc.perform(put("/api/reviews/{reviewId}", review.getId())
						.header(HttpHeaders.AUTHORIZATION, bearer(strangerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new ReviewUpdateRequest(1, "내가 바꿔버림"))))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("R003"));

		Review unchanged = reviewRepository.findById(review.getId()).orElseThrow();
		assertThat(unchanged.getContent()).isEqualTo("작성자 리뷰");
		assertThat(unchanged.getRating()).isEqualTo(9);
	}

	@Test
	@DisplayName("존재하지 않는 리뷰를 수정하면 404 R001 을 반환한다")
	void updateMissingReview() throws Exception {
		mockMvc.perform(put("/api/reviews/{reviewId}", 999999L)
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new ReviewUpdateRequest(10, "없는 리뷰"))))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("R001"));
	}

	// --- 삭제 ---

	@Test
	@DisplayName("작성자는 자신의 리뷰를 삭제할 수 있다 - 204")
	void deleteOwnReview() throws Exception {
		Review review = persistReview(owner, 9, "삭제할 리뷰");

		mockMvc.perform(delete("/api/reviews/{reviewId}", review.getId())
						.header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
				.andExpect(status().isNoContent());

		assertThat(reviewRepository.findById(review.getId())).isEmpty();
	}

	@Test
	@DisplayName("남의 리뷰는 삭제할 수 없다 - 403 R003")
	void cannotDeleteOthersReview() throws Exception {
		Review review = persistReview(owner, 9, "작성자 리뷰");

		mockMvc.perform(delete("/api/reviews/{reviewId}", review.getId())
						.header(HttpHeaders.AUTHORIZATION, bearer(strangerToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("R003"));

		assertThat(reviewRepository.findById(review.getId())).isPresent();
	}

	@Test
	@DisplayName("토큰 없이 삭제하면 401 을 반환한다")
	void deleteWithoutToken() throws Exception {
		Review review = persistReview(owner, 9, "작성자 리뷰");

		mockMvc.perform(delete("/api/reviews/{reviewId}", review.getId()))
				.andExpect(status().isUnauthorized());

		assertThat(reviewRepository.findById(review.getId())).isPresent();
	}
}
