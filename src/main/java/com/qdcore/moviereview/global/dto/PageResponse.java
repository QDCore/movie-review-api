package com.qdcore.moviereview.global.dto;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

/**
 * 페이징 응답 공통 포맷.
 * Spring 의 PageImpl 을 그대로 직렬화하면 내부 구조가 노출되고
 * 버전에 따라 JSON 형태가 바뀔 수 있어, 우리 포맷으로 고정한다.
 */
public record PageResponse<T>(
		List<T> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean first,
		boolean last
) {

	/** 외부 API 응답처럼 Spring Page 가 아닌 것을 직접 조립할 때 쓴다. */
	public static <T> PageResponse<T> of(List<T> content, int page, int size,
			long totalElements, int totalPages) {
		return new PageResponse<>(
				content,
				page,
				size,
				totalElements,
				totalPages,
				page == 0,
				totalPages == 0 || page >= totalPages - 1
		);
	}

	public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
		return new PageResponse<>(
				page.getContent().stream().map(mapper).toList(),
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages(),
				page.isFirst(),
				page.isLast()
		);
	}
}
