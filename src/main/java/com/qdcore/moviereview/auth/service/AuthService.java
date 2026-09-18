package com.qdcore.moviereview.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.qdcore.moviereview.auth.dto.LoginRequest;
import com.qdcore.moviereview.auth.dto.TokenResponse;
import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.global.security.JwtProvider;
import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

	private final MemberRepository memberRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;

	public TokenResponse login(LoginRequest request) {
		Member member = memberRepository.findByEmail(request.email())
				.orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

		if (!passwordEncoder.matches(request.password(), member.getPassword())) {
			throw new BusinessException(ErrorCode.LOGIN_FAILED);
		}

		String accessToken = jwtProvider.createAccessToken(
				member.getId(), member.getEmail(), member.getRole());

		return TokenResponse.of(accessToken, jwtProvider.getAccessTokenValiditySeconds());
	}
}
