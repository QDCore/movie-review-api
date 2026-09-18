package com.qdcore.moviereview.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewCreateRequest(

		@NotNull(message = "평점은 필수입니다.")
		@Min(value = 1, message = "평점은 1점 이상이어야 합니다.")
		@Max(value = 10, message = "평점은 10점 이하여야 합니다.")
		Integer rating,

		@NotBlank(message = "리뷰 내용은 필수입니다.")
		@Size(max = 1000, message = "리뷰는 1000자를 넘을 수 없습니다.")
		String content
) {
}
