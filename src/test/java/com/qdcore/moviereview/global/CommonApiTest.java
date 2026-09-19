package com.qdcore.moviereview.global;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.support.ApiTestSupport;

@DisplayName("공통 응답 / 예외 처리 통합 테스트")
class CommonApiTest extends ApiTestSupport {

	@Test
	@DisplayName("헬스 체크는 인증 없이 200 을 반환한다")
	void healthCheck() throws Exception {
		mockMvc.perform(get("/api/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.app").value("movie-review-api"));
	}

	@Test
	@DisplayName("JSON 문법이 깨진 요청은 500 이 아니라 400 을 반환한다")
	void malformedJsonBody() throws Exception {
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ this is not json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"))
				.andExpect(jsonPath("$.message").value("요청 본문을 읽을 수 없습니다."));
	}

	@Test
	@DisplayName("타입이 맞지 않는 필드도 400 으로 처리한다")
	void typeMismatchInBody() throws Exception {
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":{\"nested\":1},\"password\":\"pass1234\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("C001"));
	}

	@Test
	@DisplayName("지원하지 않는 HTTP 메서드는 405 C002 를 반환한다")
	void unsupportedHttpMethod() throws Exception {
		mockMvc.perform(delete("/api/auth/login"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("C002"));
	}

	@Test
	@DisplayName("회원 단건 조회는 이메일을 포함하므로 인증을 요구한다")
	void findMemberRequiresAuthentication() throws Exception {
		Member member = saveMember("moon@example.com", "문성균");

		mockMvc.perform(get("/api/members/{memberId}", member.getId()))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("A004"));
	}

	@Test
	@DisplayName("인증된 회원은 회원 정보를 조회할 수 있고 비밀번호는 노출되지 않는다")
	void findMemberWithToken() throws Exception {
		Member member = saveMember("moon@example.com", "문성균");
		String token = loginAndGetToken("moon@example.com");

		mockMvc.perform(get("/api/members/{memberId}", member.getId())
						.header(HttpHeaders.AUTHORIZATION, bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nickname").value("문성균"))
				.andExpect(jsonPath("$.password").doesNotExist());
	}

	@Test
	@DisplayName("존재하지 않는 회원을 조회하면 404 M002 를 반환한다")
	void findMissingMember() throws Exception {
		saveMember("moon@example.com", "문성균");
		String token = loginAndGetToken("moon@example.com");

		mockMvc.perform(get("/api/members/{memberId}", 999999L)
						.header(HttpHeaders.AUTHORIZATION, bearer(token)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("M002"));
	}

	@Test
	@DisplayName("모든 오류 응답은 timestamp / status / code / message / errors 형식을 지킨다")
	void errorResponseShape() throws Exception {
		saveMember("moon@example.com", "문성균");
		String token = loginAndGetToken("moon@example.com");

		mockMvc.perform(get("/api/members/{memberId}", 999999L)
						.header(HttpHeaders.AUTHORIZATION, bearer(token)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.timestamp").exists())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.code").exists())
				.andExpect(jsonPath("$.message").exists())
				.andExpect(jsonPath("$.errors").isArray());
	}
}
