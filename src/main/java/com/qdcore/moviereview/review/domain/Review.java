package com.qdcore.moviereview.review.domain;

import com.qdcore.moviereview.global.entity.BaseTimeEntity;
import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.movie.domain.Movie;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(
		name = "review",
		uniqueConstraints = @UniqueConstraint(
				name = "uk_review_movie_member",
				columnNames = {"movie_id", "member_id"}
		)
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "movie_id", nullable = false)
	private Movie movie;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Column(nullable = false)
	private int rating;

	@Column(nullable = false, length = 1000)
	private String content;

	private Review(Movie movie, Member member, int rating, String content) {
		this.movie = movie;
		this.member = member;
		this.rating = rating;
		this.content = content;
	}

	public static Review create(Movie movie, Member member, int rating, String content) {
		return new Review(movie, member, rating, content);
	}

	public void update(int rating, String content) {
		this.rating = rating;
		this.content = content;
	}

	public boolean isWrittenBy(Long memberId) {
		return this.member.getId().equals(memberId);
	}
}
