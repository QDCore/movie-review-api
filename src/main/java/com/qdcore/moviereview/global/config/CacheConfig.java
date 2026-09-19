package com.qdcore.moviereview.global.config;

import org.springframework.cache.Cache;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.context.annotation.Configuration;

import lombok.extern.slf4j.Slf4j;

/**
 * 캐시 기능을 켜고, 캐시 장애가 서비스 장애로 번지지 않게 한다.
 */
@Slf4j
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

	public static final String MOVIE_DETAIL = "movieDetail";
	public static final String MOVIE_SEARCH = "movieSearch";

	/**
	 * 캐시는 없어도 되는 것이므로, Redis 가 죽었다고 요청까지 실패시키지 않는다.
	 * 기본 동작(SimpleCacheErrorHandler)은 예외를 그대로 던져 요청이 500 이 된다.
	 */
	@Override
	public CacheErrorHandler errorHandler() {
		return new CacheErrorHandler() {

			@Override
			public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
				log.warn("캐시 조회 실패, 원본에서 가져온다: cache={} key={} ({})",
						cache.getName(), key, e.getMessage());
			}

			@Override
			public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
				log.warn("캐시 저장 실패: cache={} key={} ({})", cache.getName(), key, e.getMessage());
			}

			@Override
			public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
				log.warn("캐시 삭제 실패: cache={} key={} ({})", cache.getName(), key, e.getMessage());
			}

			@Override
			public void handleCacheClearError(RuntimeException e, Cache cache) {
				log.warn("캐시 전체 삭제 실패: cache={} ({})", cache.getName(), e.getMessage());
			}
		};
	}
}
