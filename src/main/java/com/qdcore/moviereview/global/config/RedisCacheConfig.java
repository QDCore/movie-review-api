package com.qdcore.moviereview.global.config;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.qdcore.moviereview.global.dto.PageResponse;
import com.qdcore.moviereview.movie.dto.MovieDetailResponse;
import com.qdcore.moviereview.movie.dto.MovieSummaryResponse;

/**
 * Redis 캐시 매니저.
 * 테스트에서는 spring.cache.type=simple 로 두어 이 설정을 끄고 메모리 캐시를 쓴다.
 */
@Configuration
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis", matchIfMissing = true)
public class RedisCacheConfig {

	@Bean
	public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
		ObjectMapper mapper = cacheObjectMapper();

		RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
				.disableCachingNullValues()
				.serializeKeysWith(SerializationPair.fromSerializer(new StringRedisSerializer()));

		Map<String, RedisCacheConfiguration> caches = Map.of(
				CacheConfig.MOVIE_DETAIL, base
						.entryTtl(Duration.ofMinutes(10))
						.serializeValuesWith(jsonPair(mapper, type(mapper, MovieDetailResponse.class))),

				CacheConfig.MOVIE_SEARCH, base
						.entryTtl(Duration.ofHours(1))
						.serializeValuesWith(jsonPair(mapper, pageType(mapper)))
		);

		return RedisCacheManager.builder(connectionFactory)
				.cacheDefaults(base.entryTtl(Duration.ofMinutes(10)))
				.withInitialCacheConfigurations(caches)
				.build();
	}

	/** LocalDate 를 다루려면 JavaTimeModule 이 필요하다. */
	private ObjectMapper cacheObjectMapper() {
		return JsonMapper.builder()
				.addModule(new JavaTimeModule())
				.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
				.build();
	}

	private JavaType type(ObjectMapper mapper, Class<?> clazz) {
		return mapper.getTypeFactory().constructType(clazz);
	}

	/** PageResponse<MovieSummaryResponse> 처럼 제네릭이 있는 타입은 JavaType 으로 알려줘야 한다. */
	private JavaType pageType(ObjectMapper mapper) {
		return mapper.getTypeFactory()
				.constructParametricType(PageResponse.class, MovieSummaryResponse.class);
	}

	private SerializationPair<Object> jsonPair(ObjectMapper mapper, JavaType javaType) {
		return SerializationPair.fromSerializer(new Jackson2JsonRedisSerializer<Object>(mapper, javaType));
	}
}
