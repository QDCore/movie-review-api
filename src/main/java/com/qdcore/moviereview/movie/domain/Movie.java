package com.qdcore.moviereview.movie.domain;

import java.time.LocalDate;

import com.qdcore.moviereview.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * TMDB 에서 받아온 영화 정보를 우리 DB에 저장한 것.
 * 4단계에서 TMDB API 응답으로 채워진다.
 */
@Entity
@Getter
@Table(name = "movie")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Movie extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "tmdb_id", nullable = false, unique = true)
	private Long tmdbId;

	@Column(nullable = false, length = 300)
	private String title;

	@Column(length = 2000)
	private String overview;

	@Column(name = "poster_path", length = 300)
	private String posterPath;

	@Column(name = "release_date")
	private LocalDate releaseDate;

	@Builder
	private Movie(Long tmdbId, String title, String overview, String posterPath, LocalDate releaseDate) {
		this.tmdbId = tmdbId;
		this.title = title;
		this.overview = overview;
		this.posterPath = posterPath;
		this.releaseDate = releaseDate;
	}
}
