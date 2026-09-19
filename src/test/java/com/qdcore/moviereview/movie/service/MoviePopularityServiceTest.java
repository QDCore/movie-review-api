package com.qdcore.moviereview.movie.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;

import com.qdcore.moviereview.movie.service.MoviePopularityService.PopularEntry;

@ExtendWith(MockitoExtension.class)
@DisplayName("MoviePopularityService 단위 테스트")
class MoviePopularityServiceTest {

	private static final String POPULAR_KEY = "movie:popular";

	@Mock
	private StringRedisTemplate redisTemplate;

	@Mock
	private ZSetOperations<String, String> zSetOperations;

	private MoviePopularityService service;

	@BeforeEach
	void setUp() {
		service = new MoviePopularityService(redisTemplate);
	}

	@Test
	@DisplayName("조회하면 Sorted Set 의 점수를 1 올린다")
	void increaseViewCount() {
		given(redisTemplate.opsForZSet()).willReturn(zSetOperations);

		service.increaseViewCount(27205L);

		then(zSetOperations).should().incrementScore(POPULAR_KEY, "27205", 1);
	}

	@Test
	@DisplayName("점수가 높은 순서대로 순위를 만든다")
	void findTopReturnsRankingInOrder() {
		given(redisTemplate.opsForZSet()).willReturn(zSetOperations);
		given(zSetOperations.reverseRangeWithScores(POPULAR_KEY, 0, 2L))
				.willReturn(tuples(
						TypedTuple.of("27205", 50.0),
						TypedTuple.of("603", 30.0),
						TypedTuple.of("157336", 10.0)));

		List<PopularEntry> ranking = service.findTop(3);

		assertThat(ranking).containsExactly(
				new PopularEntry(27205L, 50L),
				new PopularEntry(603L, 30L),
				new PopularEntry(157336L, 10L));
	}

	@Test
	@DisplayName("집계된 영화가 없으면 빈 목록을 준다")
	void findTopReturnsEmptyWhenNoData() {
		given(redisTemplate.opsForZSet()).willReturn(zSetOperations);
		given(zSetOperations.reverseRangeWithScores(POPULAR_KEY, 0, 9L)).willReturn(Set.of());

		assertThat(service.findTop(10)).isEmpty();
	}

	@Test
	@DisplayName("Redis 응답이 null 이어도 터지지 않는다")
	void findTopHandlesNullResult() {
		given(redisTemplate.opsForZSet()).willReturn(zSetOperations);
		given(zSetOperations.reverseRangeWithScores(POPULAR_KEY, 0, 9L)).willReturn(null);

		assertThat(service.findTop(10)).isEmpty();
	}

	@Test
	@DisplayName("Redis 가 죽어도 조회수 집계가 요청을 실패시키지 않는다")
	void increaseViewCountSurvivesRedisFailure() {
		given(redisTemplate.opsForZSet()).willReturn(zSetOperations);
		willThrow(new RedisConnectionFailureException("connection refused"))
				.given(zSetOperations).incrementScore(POPULAR_KEY, "27205", 1);

		service.increaseViewCount(27205L);
		// 예외가 밖으로 나가지 않으면 성공
	}

	@Test
	@DisplayName("Redis 가 죽으면 인기 목록은 빈 목록을 반환한다")
	void findTopSurvivesRedisFailure() {
		given(redisTemplate.opsForZSet()).willReturn(zSetOperations);
		willThrow(new RedisConnectionFailureException("connection refused"))
				.given(zSetOperations).reverseRangeWithScores(POPULAR_KEY, 0, 9L);

		assertThat(service.findTop(10)).isEmpty();
	}

	@SafeVarargs
	private Set<TypedTuple<String>> tuples(TypedTuple<String>... values) {
		return new LinkedHashSet<>(List.of(values));
	}
}
