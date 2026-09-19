package com.qdcore.moviereview.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.qdcore.moviereview.auth.dto.LoginRequest;
import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.member.dto.SignupRequest;
import com.qdcore.moviereview.support.ApiTestSupport;

@DisplayName("회원가입 / 로그인 API 통합 테스트")
class AuthApiTest extends ApiTestSupport {

	@Test
	@DisplayName("회원가입에 성공하면 201 과 Location 헤더를 반환한다")
	void signupSuccess() throws Exception {
		SignupRequest request = new SignupRequest("moon@example.com", RAW_PASSWORD, "문성균");

		mockMvc.perform(post("/api/members/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(request)))
				.andExpect(status().isCreated())
				.andExpect(header().exists(HttpHeaders.LOCATION))
				.andExpect(jsonPath("$.email").value("moon@example.com"))
				.andExpect(jsonPath("$.nickname").value("문성균"))
				.andExpect(jsonPath("$.createdAt").exists());
	}

	@Test
	@DisplayName("응답 JSON 에 비밀번호가 포함되지 않는다")
	void signupResponseHasNoPassword() throws Exception {
		SignupRequest request = new SignupRequest("moon@example.com", RAW_PASSWORD, "문성균");

		mockMvc.perform(post("/api/members/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.password").doesNotExist());
	}

	@Test
	@DisplayName("DB 에는 평문이 아닌 BCrypt 해시가 저장된다")
	void passwordIsStoredEncoded() throws Exception {
		SignupRequest request = new SignupRequest("moon@example.com", RAW_PASSWORD, "문성균");

		mockMvc.perform(post("/api/members/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(request)))
				.andExpect(status().isCreated());

		Member saved = memberRepository.findByEmail("moon@example.com").orElseThrow();
		assertThat(saved.getPassword()).isNotEqualTo(RAW_PASSWORD);
		assertThat(saved.getPassword()).startsWith("$2a$");
		assertThat(passwordEncoder.matches(RAW_PASSWORD, saved.getPassword())).isTrue();
	}

	@Test
	@DisplayName("이미 가입된 이메일이면 409 M001 을 반환한다")
	void signupDuplicateEmail() throws Exception {
		saveMember("moon@example.com", "문성균");
		SignupRequest request = new SignupRequest("moon@example.com", RAW_PASSWORD, "다른사람");

		mockMvc.perform(post("/api/members/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(request)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("M001"));
	}

	@Test
	@DisplayName("입력값이 잘못되면 400 과 함께 필드별 사유를 알려준다")
	void signupValidationFailure() throws Exception {
		SignupRequest request = new SignupRequest("not-an-email", "short", "");

		mockMvc.perform(post("/api/members/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(request)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"))
				.andExpect(jsonPath("$.errors").isNotEmpty())
				.andExpect(jsonPath("$.errors[*].field").value(
						org.hamcrest.Matchers.hasItems("email", "password", "nickname")));
	}

	@Test
	@DisplayName("로그인에 성공하면 Bearer 토큰과 만료 시간을 반환한다")
	void loginSuccess() throws Exception {
		saveMember("moon@example.com", "문성균");

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new LoginRequest("moon@example.com", RAW_PASSWORD))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.expiresIn").value(3600));
	}

	@Test
	@DisplayName("비밀번호가 틀리면 401 A001 을 반환한다")
	void loginWrongPassword() throws Exception {
		saveMember("moon@example.com", "문성균");

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new LoginRequest("moon@example.com", "wrongpass1"))))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("A001"));
	}

	@Test
	@DisplayName("가입하지 않은 이메일도 비밀번호 오류와 똑같은 응답을 준다 - 계정 열거 방어")
	void loginUnknownEmailLooksTheSame() throws Exception {
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new LoginRequest("nobody@example.com", RAW_PASSWORD))))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("A001"))
				.andExpect(jsonPath("$.message").value("이메일 또는 비밀번호가 올바르지 않습니다."));
	}

	@Test
	@DisplayName("토큰 없이 보호된 API 를 호출하면 401 A004 를 반환한다")
	void protectedApiWithoutToken() throws Exception {
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("A004"));
	}

	@Test
	@DisplayName("발급받은 토큰으로 내 정보를 조회할 수 있다")
	void meWithValidToken() throws Exception {
		saveMember("moon@example.com", "문성균");
		String token = loginAndGetToken("moon@example.com");

		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("moon@example.com"))
				.andExpect(jsonPath("$.nickname").value("문성균"));
	}

	@Test
	@DisplayName("서명이 조작된 토큰은 401 A002 로 거부한다")
	void meWithTamperedToken() throws Exception {
		saveMember("moon@example.com", "문성균");
		String token = loginAndGetToken("moon@example.com");
		String tampered = token.substring(0, token.length() - 1) + (token.endsWith("A") ? "B" : "A");

		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(tampered)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("A002"));
	}

	@Test
	@DisplayName("Bearer 접두사가 없는 헤더는 토큰으로 인식하지 않는다")
	void headerWithoutBearerPrefix() throws Exception {
		saveMember("moon@example.com", "문성균");
		String token = loginAndGetToken("moon@example.com");

		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, token))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("A004"));
	}
}
