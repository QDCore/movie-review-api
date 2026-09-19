package com.qdcore.moviereview.movie.client.dto;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * TMDB 응답의 결측값을 안전하게 변환한다.
 * 미개봉작은 release_date 가 "", poster_path 가 null, overview 가 "" 로 온다.
 */
public final class TmdbValues {

	private TmdbValues() {
	}

	public static LocalDate toLocalDate(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return LocalDate.parse(value);
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	public static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value;
	}

	public static double orZero(Double value) {
		return value == null ? 0.0 : value;
	}

	public static int orZero(Integer value) {
		return value == null ? 0 : value;
	}
}
