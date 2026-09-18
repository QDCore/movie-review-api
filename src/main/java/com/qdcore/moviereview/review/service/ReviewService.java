package com.qdcore.moviereview.review.service;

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

	@Transactional
	public ReviewResponse create(Long movieId, Long memberId, ReviewCreateRequest request) {
		Movie movie = movieRepository.findById(movieId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MOVIE_NOT_FOUND));

		if (reviewRepository.existsByMovieIdAndMemberId(movieId, memberId)) {
			throw new BusinessException(ErrorCode.DUPLICATE_REVIEW);
		}

		Member member = memberRepository.findById(memberId)
				.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));

		Review review = Review.create(movie, member, request.rating(), request.content());

		return ReviewResponse.from(reviewRepository.save(review));
	}

	public PageResponse<ReviewResponse> findByMovie(Long movieId, Pageable pageable) {
		if (!movieRepository.existsById(movieId)) {
			throw new BusinessException(ErrorCode.MOVIE_NOT_FOUND);
		}

		Page<Review> reviews = reviewRepository.findByMovieId(movieId, pageable);

		return PageResponse.of(reviews, ReviewResponse::from);
	}

	@Transactional
	public ReviewResponse update(Long reviewId, Long memberId, ReviewUpdateRequest request) {
		Review review = findOwnedReview(reviewId, memberId);

		review.update(request.rating(), request.content());

		// @LastModifiedDate 는 flush 시점에 채워지므로,
		// 응답 DTO 를 만들기 전에 강제로 반영해야 갱신된 updatedAt 을 담을 수 있다.
		reviewRepository.flush();

		return ReviewResponse.from(review);
	}

	@Transactional
	public void delete(Long reviewId, Long memberId) {
		Review review = findOwnedReview(reviewId, memberId);

		reviewRepository.delete(review);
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
