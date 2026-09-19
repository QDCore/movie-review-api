package com.qdcore.moviereview.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.member.domain.Role;

@DisplayName("JwtProvider 단위 테스트")
class JwtProviderTest {

	private static final String SECRET =
			"bW92aWUtcmV2aWV3LWxvY2FsLWRldmVsb3BtZW50LXNlY3JldC1rZXktMjU2Yml0";
	private static final String ATTACKER_SECRET =
			"YXR0YWNrZXItZm9yZ2VkLXNlY3JldC1rZXktZm9yLXRlc3Rpbmctb25seS0zODRi";

	private final JwtProvider jwtProvider = new JwtProvider(SECRET, 3600);

	@Test
	@DisplayName("발급한 토큰에서 회원 정보를 그대로 복원한다")
	void createAndParse() {
		String token = jwtProvider.createAccessToken(1L, "moon@example.com", Role.USER);

		MemberPrincipal principal = jwtProvider.parsePrincipal(token);

		assertThat(principal.memberId()).isEqualTo(1L);
		assertThat(principal.email()).isEqualTo("moon@example.com");
		assertThat(principal.role()).isEqualTo(Role.USER);
	}

	@Test
	@DisplayName("토큰은 헤더.페이로드.서명 세 부분으로 구성된다")
	void tokenHasThreeParts() {
		String token = jwtProvider.createAccessToken(1L, "moon@example.com", Role.USER);

		assertThat(token.split("[.]")).hasSize(3);
	}

	@Test
	@DisplayName("서명이 조작된 토큰은 INVALID_TOKEN 예외를 던진다")
	void rejectTamperedSignature() {
		String token = jwtProvider.createAccessToken(1L, "moon@example.com", Role.USER);
		String tampered = token.substring(0, token.length() - 1)
				+ (token.endsWith("A") ? "B" : "A");

		assertThatThrownBy(() -> jwtProvider.parsePrincipal(tampered))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.INVALID_TOKEN);
	}

	@Test
	@DisplayName("다른 비밀키로 만든 토큰은 거부한다 - 위조 방어의 핵심")
	void rejectTokenSignedWithAnotherSecret() {
		JwtProvider attacker = new JwtProvider(ATTACKER_SECRET, 3600);
		String forgedToken = attacker.createAccessToken(999L, "hacker@example.com", Role.ADMIN);

		assertThatThrownBy(() -> jwtProvider.parsePrincipal(forgedToken))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.INVALID_TOKEN);
	}

	@Test
	@DisplayName("만료된 토큰은 EXPIRED_TOKEN 예외를 던진다")
	void rejectExpiredToken() {
		JwtProvider expiredProvider = new JwtProvider(SECRET, -60);
		String expiredToken = expiredProvider.createAccessToken(1L, "moon@example.com", Role.USER);

		assertThatThrownBy(() -> jwtProvider.parsePrincipal(expiredToken))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.EXPIRED_TOKEN);
	}

	@Test
	@DisplayName("토큰 형식이 아닌 문자열은 INVALID_TOKEN 예외를 던진다")
	void rejectMalformedToken() {
		assertThatThrownBy(() -> jwtProvider.parsePrincipal("i-am-not-a-token"))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.INVALID_TOKEN);
	}

	@Test
	@DisplayName("키 길이가 256비트 미만이면 생성 단계에서 실패한다")
	void rejectShortSecret() {
		String shortSecret = "c2hvcnQta2V5";

		assertThatThrownBy(() -> new JwtProvider(shortSecret, 3600))
				.isInstanceOf(Exception.class);
	}
}
