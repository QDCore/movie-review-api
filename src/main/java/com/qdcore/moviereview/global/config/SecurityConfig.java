package com.qdcore.moviereview.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.qdcore.moviereview.global.security.JwtAccessDeniedHandler;
import com.qdcore.moviereview.global.security.JwtAuthenticationEntryPoint;
import com.qdcore.moviereview.global.security.JwtAuthenticationFilter;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

	private final JwtAuthenticationFilter jwtAuthenticationFilter;
	private final JwtAuthenticationEntryPoint authenticationEntryPoint;
	private final JwtAccessDeniedHandler accessDeniedHandler;

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
				.csrf(csrf -> csrf.disable())
				.httpBasic(basic -> basic.disable())
				.formLogin(form -> form.disable())
				.logout(logout -> logout.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))

				.authorizeHttpRequests(auth -> auth
						// 누구나 접근 가능
						.requestMatchers("/api/health", "/h2-console/**").permitAll()
						.requestMatchers("/api/members/signup", "/api/auth/login").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/movies/**").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/reviews/**").permitAll()
						// 그 외 모든 요청은 인증 필요
						.anyRequest().authenticated()
				)

				.exceptionHandling(handler -> handler
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler)
				)

				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
				.build();
	}
}
