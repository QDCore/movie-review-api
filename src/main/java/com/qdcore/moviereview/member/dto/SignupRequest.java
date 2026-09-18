package com.qdcore.moviereview.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(

		@NotBlank(message = "이메일은 필수입니다.")
		@Email(message = "이메일 형식이 올바르지 않습니다.")
		@Size(max = 100, message = "이메일은 100자를 넘을 수 없습니다.")
		String email,

		@NotBlank(message = "비밀번호는 필수입니다.")
		@Size(min = 8, max = 64, message = "비밀번호는 8자 이상 64자 이하여야 합니다.")
		@Pattern(
				regexp = "^(?=.*[A-Za-z])(?=.*[0-9]).+$",
				message = "비밀번호는 영문과 숫자를 모두 포함해야 합니다."
		)
		String password,

		@NotBlank(message = "닉네임은 필수입니다.")
		@Size(min = 2, max = 30, message = "닉네임은 2자 이상 30자 이하여야 합니다.")
		String nickname
) {
}
