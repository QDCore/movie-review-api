package com.qdcore.moviereview.review.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.qdcore.moviereview.global.config.JpaAuditingConfig;
import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.member.repository.MemberRepository;
import com.qdcore.moviereview.movie.domain.Movie;
import com.qdcore.moviereview.movie.repository.MovieRepository;
import com.qdcore.moviereview.review.domain.Review;

@DataJpaTest
@Import(JpaAuditingConfig.class)
@DisplayName("ReviewRepository 슬라이스 테스트")
class ReviewRepositoryTest {

	@Autowired
	private ReviewRepository reviewRepository;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private MovieRepository movieRepository;

	@Autowired
	private TestEntityManager entityManager;

	private Movie movie;
	private Member moon;
	private Member other;

	@BeforeEach
	void setUp() {
		movie = movieRepository.save(Movie.builder()
				.tmdbId(603L)
				.title("매트릭스")
				.overview("가상현실을 소재로 한 SF 영화")
				.posterPath("/matrix.jpg")
				.releaseDate(LocalDate.of(1999, 5, 15))
				.build());

		moon = memberRepository.save(Member.createUser("moon@example.com", "encoded", "문성균"));
		other = memberRepository.save(Member.createUser("other@example.com", "encoded", "다른회원"));
	}

	@Test
	@DisplayName("저장하면 createdAt / updatedAt 이 자동으로 채워진다")
	void auditingFieldsAreFilledAutomatically() {
		Review review = reviewRepository.save(Review.create(movie, moon, 9, "인생 영화"));

		assertThat(review.getCreatedAt()).isNotNull();
		assertThat(review.getUpdatedAt()).isNotNull();
	}

	@Test
	@DisplayName("내용을 수정하면 updatedAt 만 갱신되고 createdAt 은 유지된다")
	void updatedAtChangesOnUpdate() {
		Review review = reviewRepository.save(Review.create(movie, moon, 9, "인생 영화"));
		entityManager.flush();
		var createdAt = review.getCreatedAt();
		var beforeUpdate = review.getUpdatedAt();

		review.update(10, "다시 보니 만점");
		reviewRepository.flush();

		assertThat(review.getCreatedAt()).isEqualTo(createdAt);
		assertThat(review.getUpdatedAt()).isAfterOrEqualTo(beforeUpdate);
	}

	@Test
	@DisplayName("같은 회원이 같은 영화에 리뷰를 두 번 남기면 DB 제약에 걸린다")
	void rejectDuplicateReviewByUniqueConstraint() {
		reviewRepository.save(Review.create(movie, moon, 9, "첫 번째 리뷰"));
		entityManager.flush();

		assertThatThrownBy(() -> {
			reviewRepository.save(Review.create(movie, moon, 8, "두 번째 리뷰"));
			reviewRepository.flush();
		}).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("다른 회원은 같은 영화에 리뷰를 남길 수 있다")
	void allowReviewsFromDifferentMembers() {
		reviewRepository.save(Review.create(movie, moon, 9, "문성균의 리뷰"));
		reviewRepository.save(Review.create(movie, other, 7, "다른회원의 리뷰"));

		reviewRepository.flush();

		assertThat(reviewRepository.count()).isEqualTo(2);
	}

	@Test
	@DisplayName("existsByMovieIdAndMemberId 는 작성 여부를 정확히 판별한다")
	void existsByMovieIdAndMemberId() {
		reviewRepository.save(Review.create(movie, moon, 9, "인생 영화"));
		entityManager.flush();

		assertThat(reviewRepository.existsByMovieIdAndMemberId(movie.getId(), moon.getId())).isTrue();
		assertThat(reviewRepository.existsByMovieIdAndMemberId(movie.getId(), other.getId())).isFalse();
	}

	@Test
	@DisplayName("영화별 리뷰를 최신순으로 페이징 조회한다")
	void findByMovieIdWithPaging() {
		reviewRepository.save(Review.create(movie, moon, 9, "첫 번째"));
		reviewRepository.save(Review.create(movie, other, 7, "두 번째"));
		entityManager.flush();
		entityManager.clear();

		Page<Review> firstPage = reviewRepository.findByMovieId(
				movie.getId(), PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt")));

		assertThat(firstPage.getContent()).hasSize(1);
		assertThat(firstPage.getTotalElements()).isEqualTo(2);
		assertThat(firstPage.getTotalPages()).isEqualTo(2);
		assertThat(firstPage.isFirst()).isTrue();
		assertThat(firstPage.isLast()).isFalse();
	}

	@Test
	@DisplayName("EntityGraph 덕분에 목록 조회 후 작성자 정보를 추가 쿼리 없이 읽는다")
	void fetchJoinsMemberWithEntityGraph() {
		reviewRepository.save(Review.create(movie, moon, 9, "인생 영화"));
		entityManager.flush();
		entityManager.clear();

		Page<Review> reviews = reviewRepository.findByMovieId(movie.getId(), PageRequest.of(0, 10));
		Review loaded = reviews.getContent().get(0);

		// 영속성 컨텍스트를 비웠는데도 member 가 프록시가 아닌 실제 객체로 채워져 있다.
		assertThat(Hibernate.isInitialized(loaded.getMember())).isTrue();
		assertThat(loaded.getMember().getNickname()).isEqualTo("문성균");
	}

	@Test
	@DisplayName("다른 영화의 리뷰는 조회되지 않는다")
	void doesNotReturnReviewsOfOtherMovies() {
		Movie otherMovie = movieRepository.save(Movie.builder()
				.tmdbId(27205L).title("인셉션").build());

		reviewRepository.save(Review.create(movie, moon, 9, "매트릭스 리뷰"));
		reviewRepository.save(Review.create(otherMovie, moon, 8, "인셉션 리뷰"));
		entityManager.flush();

		Page<Review> reviews = reviewRepository.findByMovieId(movie.getId(), PageRequest.of(0, 10));

		assertThat(reviews.getTotalElements()).isEqualTo(1);
		assertThat(reviews.getContent().get(0).getContent()).isEqualTo("매트릭스 리뷰");
	}
}
