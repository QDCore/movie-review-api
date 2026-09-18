package com.qdcore.moviereview.review.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.qdcore.moviereview.review.domain.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {

	@EntityGraph(attributePaths = {"member"})
	Page<Review> findByMovieId(Long movieId, Pageable pageable);

	@EntityGraph(attributePaths = {"member", "movie"})
	Optional<Review> findWithMemberAndMovieById(Long id);

	boolean existsByMovieIdAndMemberId(Long movieId, Long memberId);
}
