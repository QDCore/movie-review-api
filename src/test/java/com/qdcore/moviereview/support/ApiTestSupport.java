package com.qdcore.moviereview.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qdcore.moviereview.auth.dto.LoginRequest;
import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.member.repository.MemberRepository;
import com.qdcore.moviereview.movie.client.TmdbClient;
import com.qdcore.moviereview.movie.domain.Movie;
import com.qdcore.moviereview.movie.repository.MovieRepository;
import com.qdcore.moviereview.movie.service.MoviePopularityService;
import com.qdcore.moviereview.review.repository.ReviewRepository;

/**
 * API 통합 테스트 공통 준비 코드.
 * 각 테스트는 자기가 쓸 데이터를 직접 만들고, 실행 전 DB 를 비워 서로 간섭하지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class ApiTestSupport {

	protected static final String RAW_PASSWORD = "pass1234";

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected ObjectMapper objectMapper;

	@Autowired
	protected MemberRepository memberRepository;

	@Autowired
	protected MovieRepository movieRepository;

	@Autowired
	protected ReviewRepository reviewRepository;

	@Autowired
	protected PasswordEncoder passwordEncoder;

	/**
	 * 테스트가 실제 TMDB 를 호출하면 네트워크 상태에 따라 결과가 흔들리고 호출 한도도 소모된다.
	 * 가짜로 바꿔서 외부와 무관하게 만든다.
	 */
	@MockitoBean
	protected TmdbClient tmdbClient;

	/** 조회수 집계는 Redis 에 의존하므로 테스트에서는 가짜로 바꾼다. */
	@MockitoBean
	protected MoviePopularityService moviePopularityService;

	@Autowired
	protected CacheManager cacheManager;

	@BeforeEach
	void cleanDatabase() {
		reviewRepository.deleteAll();
		memberRepository.deleteAll();
		movieRepository.deleteAll();
		clearCaches();
	}

	protected void clearCaches() {
		cacheManager.getCacheNames()
				.forEach(name -> cacheManager.getCache(name).clear());
	}

	protected Member saveMember(String email, String nickname) {
		return memberRepository.save(
				Member.createUser(email, passwordEncoder.encode(RAW_PASSWORD), nickname));
	}

	protected Movie saveMovie(long tmdbId, String title) {
		return movieRepository.save(Movie.builder().tmdbId(tmdbId).title(title).build());
	}

	protected String loginAndGetToken(String email) throws Exception {
		String response = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json(new LoginRequest(email, RAW_PASSWORD))))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString(StandardCharsets.UTF_8);

		return objectMapper.readTree(response).get("accessToken").asText();
	}

	protected String bearer(String token) {
		return "Bearer " + token;
	}

	protected String json(Object value) throws Exception {
		return objectMapper.writeValueAsString(value);
	}
}
