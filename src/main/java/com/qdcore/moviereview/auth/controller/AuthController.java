package com.qdcore.moviereview.auth.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.qdcore.moviereview.auth.dto.LoginRequest;
import com.qdcore.moviereview.auth.dto.TokenResponse;
import com.qdcore.moviereview.auth.service.AuthService;
import com.qdcore.moviereview.global.security.MemberPrincipal;
import com.qdcore.moviereview.member.dto.MemberResponse;
import com.qdcore.moviereview.member.service.MemberService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;
	private final MemberService memberService;

	@PostMapping("/login")
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
		return ResponseEntity.ok(authService.login(request));
	}

	/** 토큰으로 내 정보 조회. 인증 동작 확인용. */
	@GetMapping("/me")
	public ResponseEntity<MemberResponse> me(@AuthenticationPrincipal MemberPrincipal principal) {
		return ResponseEntity.ok(memberService.findById(principal.memberId()));
	}
}
