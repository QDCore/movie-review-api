package com.qdcore.moviereview.movie.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 영화 조회수 랭킹. Redis Sorted Set 으로 관리한다.
 *
 * Redis 장애가 영화 조회 자체를 막으면 안 되므로, 모든 연산은 실패해도 조용히 넘어간다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MoviePopularityService {

	private static final String POPULAR_KEY = "movie:popular";

	private final StringRedisTemplate redisTemplate;

	/** 조회 1회를 점수에 더한다. */
	public void increaseViewCount(long tmdbId) {
		try {
			redisTemplate.opsForZSet().incrementScore(POPULAR_KEY, String.valueOf(tmdbId), 1);
		} catch (DataAccessException e) {
			log.warn("조회수 집계 실패(무시): tmdbId={} ({})", tmdbId, e.getMessage());
		}
	}

	/** 조회수 상위 영화의 tmdbId 를 순위대로 반환한다. */
	public List<PopularEntry> findTop(int limit) {
		try {
			Set<TypedTuple<String>> tuples =
					redisTemplate.opsForZSet().reverseRangeWithScores(POPULAR_KEY, 0, limit - 1L);

			if (tuples == null || tuples.isEmpty()) {
				return List.of();
			}

			List<PopularEntry> entries = new ArrayList<>(tuples.size());
			for (TypedTuple<String> tuple : tuples) {
				if (tuple.getValue() == null) {
					continue;
				}
				long score = tuple.getScore() == null ? 0L : tuple.getScore().longValue();
				entries.add(new PopularEntry(Long.parseLong(tuple.getValue()), score));
			}
			return entries;

		} catch (DataAccessException e) {
			log.warn("인기 영화 조회 실패(빈 목록 반환): {}", e.getMessage());
			return List.of();
		}
	}

	public record PopularEntry(long tmdbId, long viewCount) {
	}
}
