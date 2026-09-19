package com.qdcore.moviereview.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.member.domain.Member;
import com.qdcore.moviereview.member.domain.Role;
import com.qdcore.moviereview.member.dto.MemberResponse;
import com.qdcore.moviereview.member.dto.SignupRequest;
import com.qdcore.moviereview.member.repository.MemberRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberService 단위 테스트")
class MemberServiceTest {

	@Mock
	private MemberRepository memberRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@InjectMocks
	private MemberService memberService;

	private final SignupRequest request =
			new SignupRequest("moon@example.com", "pass1234", "문성균");

	@Test
	@DisplayName("이미 사용 중인 이메일이면 DUPLICATE_EMAIL 예외를 던지고 저장하지 않는다")
	void rejectDuplicateEmail() {
		given(memberRepository.existsByEmail("moon@example.com")).willReturn(true);

		assertThatThrownBy(() -> memberService.signup(request))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.DUPLICATE_EMAIL);

		then(memberRepository).should(never()).save(any(Member.class));
	}

	@Test
	@DisplayName("비밀번호는 평문이 아니라 암호화된 값으로 저장된다")
	void encodePasswordBeforeSave() {
		given(memberRepository.existsByEmail(anyString())).willReturn(false);
		given(passwordEncoder.encode("pass1234")).willReturn("$2a$10$encoded-value");
		given(memberRepository.save(any(Member.class))).willAnswer(call -> call.getArgument(0));

		memberService.signup(request);

		ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
		then(memberRepository).should().save(captor.capture());

		Member saved = captor.getValue();
		assertThat(saved.getPassword()).isEqualTo("$2a$10$encoded-value");
		assertThat(saved.getPassword()).isNotEqualTo("pass1234");
	}

	@Test
	@DisplayName("가입한 회원의 권한은 항상 USER 다")
	void newMemberAlwaysHasUserRole() {
		given(memberRepository.existsByEmail(anyString())).willReturn(false);
		given(passwordEncoder.encode(anyString())).willReturn("encoded");
		given(memberRepository.save(any(Member.class))).willAnswer(call -> call.getArgument(0));

		memberService.signup(request);

		ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
		then(memberRepository).should().save(captor.capture());

		assertThat(captor.getValue().getRole()).isEqualTo(Role.USER);
	}

	@Test
	@DisplayName("응답 DTO 에는 비밀번호가 담기지 않는다")
	void responseDoesNotExposePassword() {
		given(memberRepository.existsByEmail(anyString())).willReturn(false);
		given(passwordEncoder.encode(anyString())).willReturn("encoded");
		given(memberRepository.save(any(Member.class))).willAnswer(call -> call.getArgument(0));

		MemberResponse response = memberService.signup(request);

		assertThat(response.email()).isEqualTo("moon@example.com");
		assertThat(response.nickname()).isEqualTo("문성균");
		assertThat(response.toString()).doesNotContain("encoded");
	}

	@Test
	@DisplayName("없는 회원을 조회하면 MEMBER_NOT_FOUND 예외를 던진다")
	void memberNotFound() {
		given(memberRepository.findById(999L)).willReturn(Optional.empty());

		assertThatThrownBy(() -> memberService.findById(999L))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
	}
}
