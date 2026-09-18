package com.qdcore.moviereview.global.security;

import com.qdcore.moviereview.member.domain.Role;

/**
 * 인증된 사용자 정보. JWT 페이로드에서 복원되며, DB 조회 없이 사용한다.
 */
public record MemberPrincipal(Long memberId, String email, Role role) {
}
