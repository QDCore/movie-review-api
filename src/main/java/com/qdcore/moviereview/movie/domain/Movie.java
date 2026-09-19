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

	@Column(name = "original_title", length = 300)
	private String originalTitle;

	@Column(length = 2000)
	private String overview;

	@Column(name = "poster_path", length = 300)
	private String posterPath;

	@Column(name = "release_date")
	private LocalDate releaseDate;

	@Column(name = "runtime")
	private Integer runtime;

	// 기본형(double)은 null 을 담을 수 없으므로 컬럼도 NOT NULL 로 맞춘다.
	@Column(name = "vote_average", nullable = false)
	private double voteAverage;

	@Builder
	private Movie(Long tmdbId, String title, String originalTitle, String overview,
			String posterPath, LocalDate releaseDate, Integer runtime, double voteAverage) {
		this.tmdbId = tmdbId;
		this.title = title;
		this.originalTitle = originalTitle;
		this.overview = overview;
		this.posterPath = posterPath;
		this.releaseDate = releaseDate;
		this.runtime = runtime;
		this.voteAverage = voteAverage;
	}

	/** TMDB 에서 다시 받아온 정보로 갱신한다. 제목이나 평점은 시간이 지나며 바뀐다. */
	public void refresh(String title, String originalTitle, String overview, String posterPath,
			LocalDate releaseDate, Integer runtime, double voteAverage) {
		this.title = title;
		this.originalTitle = originalTitle;
		this.overview = overview;
		this.posterPath = posterPath;
		this.releaseDate = releaseDate;
		this.runtime = runtime;
		this.voteAverage = voteAverage;
	}
}
