package com.qdcore.moviereview.movie.service;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Component;

import com.qdcore.moviereview.global.config.CacheConfig;

import lombok.extern.slf4j.Slf4j;

/**
 * 리뷰가 바뀌면 영화 상세 캐시(평균 평점 / 리뷰 수)가 낡은 값이 되므로 지워준다.
 *
 * 별도 Bean 으로 둔 이유: @CacheEvict 는 스프링 프록시가 가로채서 동작하는데,
 * 같은 클래스 안에서 메서드를 직접 호출하면 프록시를 거치지 않아 무시된다(self-invocation).
 */
@Slf4j
@Component
public class MovieCacheEvictor {

	@CacheEvict(cacheNames = CacheConfig.MOVIE_DETAIL, key = "#tmdbId")
	public void evictDetail(long tmdbId) {
		log.debug("영화 상세 캐시 삭제: tmdbId={}", tmdbId);
	}
}
