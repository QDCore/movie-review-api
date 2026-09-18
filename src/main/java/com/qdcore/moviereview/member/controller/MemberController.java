package com.qdcore.moviereview.member.controller;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.qdcore.moviereview.member.dto.MemberResponse;
import com.qdcore.moviereview.member.dto.SignupRequest;
import com.qdcore.moviereview.member.service.MemberService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

	private final MemberService memberService;

	@PostMapping("/signup")
	public ResponseEntity<MemberResponse> signup(@Valid @RequestBody SignupRequest request) {
		MemberResponse response = memberService.signup(request);

		return ResponseEntity
				.created(URI.create("/api/members/" + response.id()))
				.body(response);
	}

	@GetMapping("/{memberId}")
	public ResponseEntity<MemberResponse> findOne(@PathVariable Long memberId) {
		return ResponseEntity.ok(memberService.findById(memberId));
	}
}
