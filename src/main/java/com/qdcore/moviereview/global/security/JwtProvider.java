package com.qdcore.moviereview.global.security;

import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.member.domain.Role;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtProvider {

	private static final String CLAIM_EMAIL = "email";
	private static final String CLAIM_ROLE = "role";

	private final SecretKey secretKey;
	private final long accessTokenValiditySeconds;

	public JwtProvider(
			@Value("${jwt.secret}") String secret,
			@Value("${jwt.access-token-validity-seconds}") long accessTokenValiditySeconds
	) {
		this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
		this.accessTokenValiditySeconds = accessTokenValiditySeconds;
	}

	public String createAccessToken(Long memberId, String email, Role role) {
		Date now = new Date();
		Date expiresAt = new Date(now.getTime() + accessTokenValiditySeconds * 1000);

		return Jwts.builder()
				.subject(String.valueOf(memberId))
				.claim(CLAIM_EMAIL, email)
				.claim(CLAIM_ROLE, role.name())
				.issuedAt(now)
				.expiration(expiresAt)
				.signWith(secretKey)
				.compact();
	}

	public MemberPrincipal parsePrincipal(String token) {
		Claims claims = parseClaims(token);

		return new MemberPrincipal(
				Long.valueOf(claims.getSubject()),
				claims.get(CLAIM_EMAIL, String.class),
				Role.valueOf(claims.get(CLAIM_ROLE, String.class))
		);
	}

	public long getAccessTokenValiditySeconds() {
		return accessTokenValiditySeconds;
	}

	private Claims parseClaims(String token) {
		try {
			return Jwts.parser()
					.verifyWith(secretKey)
					.build()
					.parseSignedClaims(token)
					.getPayload();
		} catch (ExpiredJwtException e) {
			throw new BusinessException(ErrorCode.EXPIRED_TOKEN);
		} catch (JwtException | IllegalArgumentException e) {
			throw new BusinessException(ErrorCode.INVALID_TOKEN);
		}
	}
}
