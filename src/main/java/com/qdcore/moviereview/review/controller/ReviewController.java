package com.qdcore.moviereview.review.controller;

import java.net.URI;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.qdcore.moviereview.global.dto.PageResponse;
import com.qdcore.moviereview.global.security.MemberPrincipal;
import com.qdcore.moviereview.review.dto.ReviewCreateRequest;
import com.qdcore.moviereview.review.dto.ReviewResponse;
import com.qdcore.moviereview.review.dto.ReviewUpdateRequest;
import com.qdcore.moviereview.review.service.ReviewService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class ReviewController {

	private final ReviewService reviewService;

	@PostMapping("/api/movies/{movieId}/reviews")
	public ResponseEntity<ReviewResponse> create(
			@PathVariable Long movieId,
			@AuthenticationPrincipal MemberPrincipal principal,
			@Valid @RequestBody ReviewCreateRequest request
	) {
		ReviewResponse response = reviewService.create(movieId, principal.memberId(), request);

		return ResponseEntity
				.created(URI.create("/api/reviews/" + response.id()))
				.body(response);
	}

	@GetMapping("/api/movies/{movieId}/reviews")
	public ResponseEntity<PageResponse<ReviewResponse>> findByMovie(
			@PathVariable Long movieId,
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
	) {
		return ResponseEntity.ok(reviewService.findByMovie(movieId, pageable));
	}

	@PutMapping("/api/reviews/{reviewId}")
	public ResponseEntity<ReviewResponse> update(
			@PathVariable Long reviewId,
			@AuthenticationPrincipal MemberPrincipal principal,
			@Valid @RequestBody ReviewUpdateRequest request
	) {
		return ResponseEntity.ok(reviewService.update(reviewId, principal.memberId(), request));
	}

	@DeleteMapping("/api/reviews/{reviewId}")
	public ResponseEntity<Void> delete(
			@PathVariable Long reviewId,
			@AuthenticationPrincipal MemberPrincipal principal
	) {
		reviewService.delete(reviewId, principal.memberId());

		return ResponseEntity.noContent().build();
	}
}
