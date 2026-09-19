package com.qdcore.moviereview.review.dto;

import java.time.LocalDateTime;

import com.qdcore.moviereview.review.domain.Review;

public record ReviewResponse(
		Long id,
		Long tmdbId,
		Long memberId,
		String nickname,
		int rating,
		String content,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {

	public static ReviewResponse from(Review review) {
		return new ReviewResponse(
				review.getId(),
				review.getMovie().getTmdbId(),
				review.getMember().getId(),
				review.getMember().getNickname(),
				review.getRating(),
				review.getContent(),
				review.getCreatedAt(),
				review.getUpdatedAt()
		);
	}
}
