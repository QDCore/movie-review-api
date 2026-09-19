package com.qdcore.moviereview.movie.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.time.Duration;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.qdcore.moviereview.global.exception.BusinessException;
import com.qdcore.moviereview.global.exception.ErrorCode;
import com.qdcore.moviereview.movie.client.dto.TmdbMovieDetail;
import com.qdcore.moviereview.movie.client.dto.TmdbSearchResponse;
import com.qdcore.moviereview.movie.config.TmdbProperties;

/**
 * 실제 네트워크 없이 TmdbClient 를 검증한다.
 * MockRestServiceServer 가 RestClient 의 응답을 가로채 우리가 정한 값으로 돌려준다.
 */
@DisplayName("TmdbClient 단위 테스트")
class TmdbClientTest {

	private static final String BASE_URL = "https://api.themoviedb.org/3";

	private MockRestServiceServer server;
	private TmdbClient tmdbClient;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
		server = MockRestServiceServer.bindTo(builder).build();

		TmdbProperties properties = new TmdbProperties(
				BASE_URL, "test-token", "ko-KR", "https://image.tmdb.org/t/p/w500",
				Duration.ofSeconds(3), Duration.ofSeconds(5));

		tmdbClient = new TmdbClient(builder.build(), properties);
	}

	@Test
	@DisplayName("검색 요청 URL 에 query / language / page 가 모두 담긴다")
	void buildsSearchUrlWithAllParameters() {
		server.expect(requestTo(Matchers.allOf(
						Matchers.startsWith(BASE_URL + "/search/movie"),
						Matchers.containsString("query=%EC%9D%B8%EC%85%89%EC%85%98"),
						Matchers.containsString("language=ko-KR"),
						Matchers.containsString("page=2"),
						Matchers.containsString("include_adult=false"))))
				.andRespond(withSuccess(emptySearchJson(), MediaType.APPLICATION_JSON));

		tmdbClient.searchMovies("인셉션", 2);

		server.verify();
	}

	@Test
	@DisplayName("스네이크 케이스 응답을 카멜 케이스 필드로 매핑한다")
	void mapsSnakeCaseToCamelCase() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/search/movie")))
				.andRespond(withSuccess(searchJson(), MediaType.APPLICATION_JSON));

		TmdbSearchResponse response = tmdbClient.searchMovies("인셉션", 1);

		assertThat(response.page()).isEqualTo(1);
		assertThat(response.totalPages()).isEqualTo(1);
		assertThat(response.totalResults()).isEqualTo(12);
		assertThat(response.safeResults()).hasSize(1);
		assertThat(response.safeResults().get(0).originalTitle()).isEqualTo("Inception");
		assertThat(response.safeResults().get(0).posterPath()).isEqualTo("/poster.jpg");
		assertThat(response.safeResults().get(0).voteAverage()).isEqualTo(8.4);
	}

	@Test
	@DisplayName("results 가 null 이어도 safeResults 는 빈 리스트를 준다")
	void safeResultsNeverReturnsNull() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/search/movie")))
				.andRespond(withSuccess("{\"page\":1,\"total_pages\":0,\"total_results\":0}",
						MediaType.APPLICATION_JSON));

		TmdbSearchResponse response = tmdbClient.searchMovies("없는검색어", 1);

		assertThat(response.safeResults()).isEmpty();
	}

	@Test
	@DisplayName("상세 조회 응답을 TmdbMovieDetail 로 매핑한다")
	void mapsMovieDetail() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/movie/27205")))
				.andRespond(withSuccess(detailJson(), MediaType.APPLICATION_JSON));

		TmdbMovieDetail detail = tmdbClient.findMovieDetail(27205L);

		assertThat(detail.id()).isEqualTo(27205L);
		assertThat(detail.title()).isEqualTo("인셉션");
		assertThat(detail.runtime()).isEqualTo(148);
		assertThat(detail.releaseDate()).isEqualTo("2010-07-15");
	}

	@Test
	@DisplayName("TMDB 가 404 를 주면 MOVIE_NOT_FOUND 로 번역한다")
	void translatesNotFound() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/movie/999999")))
				.andRespond(withStatus(HttpStatus.NOT_FOUND));

		assertThatThrownBy(() -> tmdbClient.findMovieDetail(999999L))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.MOVIE_NOT_FOUND);
	}

	@Test
	@DisplayName("TMDB 가 401 을 주어도 사용자에게는 내부 사정을 드러내지 않는다")
	void translatesUnauthorized() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/movie/27205")))
				.andRespond(withStatus(HttpStatus.UNAUTHORIZED));

		assertThatThrownBy(() -> tmdbClient.findMovieDetail(27205L))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.MOVIE_NOT_FOUND);
	}

	@Test
	@DisplayName("TMDB 서버 오류(5xx)는 TMDB_REQUEST_FAILED 로 번역한다")
	void translatesServerError() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/movie/27205")))
				.andRespond(withServerError());

		assertThatThrownBy(() -> tmdbClient.findMovieDetail(27205L))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.TMDB_REQUEST_FAILED);
	}

	@Test
	@DisplayName("검색 중 오류 응답도 TMDB_REQUEST_FAILED 로 번역한다")
	void translatesSearchError() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/search/movie")))
				.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

		assertThatThrownBy(() -> tmdbClient.searchMovies("인셉션", 1))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.TMDB_REQUEST_FAILED);
	}

	@Test
	@DisplayName("연결 실패 / 타임아웃은 TMDB_UNAVAILABLE 로 번역한다")
	void translatesConnectionFailure() {
		server.expect(requestTo(Matchers.startsWith(BASE_URL + "/search/movie")))
				.andRespond(withException(new IOException("connect timed out")));

		assertThatThrownBy(() -> tmdbClient.searchMovies("인셉션", 1))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.TMDB_UNAVAILABLE);
	}

	private String emptySearchJson() {
		return "{\"page\":1,\"results\":[],\"total_pages\":0,\"total_results\":0}";
	}

	private String searchJson() {
		return """
				{
				  "page": 1,
				  "total_pages": 1,
				  "total_results": 12,
				  "results": [
				    {
				      "id": 27205,
				      "title": "인셉션",
				      "original_title": "Inception",
				      "overview": "타인의 꿈에 들어가는 이야기",
				      "poster_path": "/poster.jpg",
				      "release_date": "2010-07-15",
				      "vote_average": 8.4,
				      "vote_count": 40193,
				      "genre_ids": [28, 878]
				    }
				  ]
				}
				""";
	}

	private String detailJson() {
		return """
				{
				  "id": 27205,
				  "title": "인셉션",
				  "original_title": "Inception",
				  "overview": "타인의 꿈에 들어가는 이야기",
				  "poster_path": "/poster.jpg",
				  "release_date": "2010-07-15",
				  "runtime": 148,
				  "vote_average": 8.4,
				  "vote_count": 40193,
				  "budget": 160000000
				}
				""";
	}
}
