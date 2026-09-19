package com.qdcore.moviereview.review.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.qdcore.moviereview.global.dto.PageResponse;
import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.member.repository.MemberRepository;
import com.qdcore.moviereview.movie.domain.Movie;
import com.qdcore.moviereview.movie.repository.MovieRepository;
import com.qdcore.moviereview.movie.service.MovieCacheEvictor;
import com.qdcore.moviereview.movie.service.MovieService;
import com.qdcore.moviereview.review.domain.Review;
import com.qdcore.moviereview.review.dto.ReviewCreateRequest;
import com.qdcore.moviereview.review.dto.ReviewResponse;
import com.qdcore.moviereview.review.dto.ReviewUpdateRequest;
import com.qdcore.moviereview.review.repository.ReviewRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

	private final ReviewRepository reviewRepository;
	private final MovieRepository movieRepository;
	private final MemberRepository memberRepository;
	private final MovieService movieService;
	private final MovieCacheEvictor movieCacheEvictor;

	/** tmdbId 로 리뷰를 작성한다. 우리 DB 에 없는 영화면 TMDB 에서 받아와 저장한 뒤 진행한다. */
	@Transactional
	public ReviewResponse create(long tmdbId, Long memberId, ReviewCreateRequest request) {
		Movie movie = movieService.getOrFetch(tmdbId);

		if (reviewRepository.existsByMovieIdAndMemberId(movie.getId(), memberId)) {
			throw new BusinessException(ErrorCode.DUPLICATE_REVIEW);
		}

		Member member = memberRepository.findById(memberId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));

		Review review = Review.create(movie, member, request.rating(), request.content());
		ReviewResponse response = ReviewResponse.from(reviewRepository.save(review));

		movieCacheEvictor.evictDetail(movie.getTmdbId());

		return response;
	}

	/**
	 * 영화별 리뷰 목록.
	 * 우리 DB 에 영화 레코드가 없다는 것은 리뷰가 한 건도 없다는 뜻이므로 빈 페이지를 돌려준다.
	 * (조회 요청 때문에 영화를 저장하거나 TMDB 를 호출하지 않는다.)
	 */
	public PageResponse<ReviewResponse> findByMovie(long tmdbId, Pageable pageable) {
		return movieRepository.findByTmdbId(tmdbId)
				.map(movie -> {
					Page<Review> reviews = reviewRepository.findByMovieId(movie.getId(), pageable);
					return PageResponse.of(reviews, ReviewResponse::from);
				})
				.orElseGet(() -> PageResponse.of(
						List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0, 0));
	}

	@Transactional
	public ReviewResponse update(Long reviewId, Long memberId, ReviewUpdateRequest request) {
		Review review = findOwnedReview(reviewId, memberId);

		review.update(request.rating(), request.content());

		// @LastModifiedDate 는 flush 시점에 채워지므로,
		// 응답 DTO 를 만들기 전에 강제로 반영해야 갱신된 updatedAt 을 담을 수 있다.
		reviewRepository.flush();

		movieCacheEvictor.evictDetail(review.getMovie().getTmdbId());

		return ReviewResponse.from(review);
	}

	@Transactional
	public void delete(Long reviewId, Long memberId) {
		Review review = findOwnedReview(reviewId, memberId);
		long tmdbId = review.getMovie().getTmdbId();

		reviewRepository.delete(review);

		movieCacheEvictor.evictDetail(tmdbId);
	}

	private Review findOwnedReview(Long reviewId, Long memberId) {
		Review review = reviewRepository.findWithMemberAndMovieById(reviewId)
				.orElseThrow(() -> new BusinessException(ErrorCode.REVIEW_NOT_FOUND));

		if (!review.isWrittenBy(memberId)) {
			throw new BusinessException(ErrorCode.REVIEW_ACCESS_DENIED);
		}

		return review;
	}
}
