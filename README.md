# 🎬 MovieReview API

[![CI](https://github.com/QDCore/movie-review-api/actions/workflows/ci.yml/badge.svg)](https://github.com/QDCore/movie-review-api/actions/workflows/ci.yml)
[![CD](https://github.com/QDCore/movie-review-api/actions/workflows/cd.yml/badge.svg)](https://github.com/QDCore/movie-review-api/actions/workflows/cd.yml)

TMDB 영화 정보를 가져와 캐싱하고, 회원이 영화별로 리뷰·평점을 남기는 커뮤니티 백엔드 API.

`git push` 하면 테스트 → 이미지 빌드 → AWS EC2 배포까지 자동으로 진행된다.

| | |
|---|---|
| **배포 주소** | http://54.180.109.123 |
| **테스트** | 100개 · 라인 커버리지 94% · 분기 91% |
| **인프라** | AWS EC2 t3.micro (1GB RAM) · Docker Compose · GitHub Actions |
| **가동 기록** | 컨테이너 3개 7일 연속 무중단 (재시작 0회) |

---

## 목차

- [바로 써보기](#바로-써보기)
- [아키텍처](#아키텍처)
- [기술 스택](#기술-스택)
- [핵심 구현과 트러블슈팅](#핵심-구현과-트러블슈팅) ← **이 프로젝트에서 실제로 부딪힌 문제들**
- [API 명세](#api-명세)
- [테스트](#테스트)
- [실행 방법](#실행-방법)
- [운영 구성](#운영-구성)
- [패키지 구조](#패키지-구조)

---

## 바로 써보기

로그인 없이 호출할 수 있다.

```bash
curl "http://54.180.109.123/api/movies?query=inception"
```

```jsonc
{
  "content": [
    {
      "tmdbId": 27205,
      "title": "인셉션",
      "originalTitle": "Inception",
      "overview": "타인의 꿈에 들어가 생각을 훔치는 특수 보안요원 코브...",
      "posterUrl": "https://image.tmdb.org/t/p/w500/atSxEGstxXRoSKDQFBgqQ5lpGSt.jpg",
      "releaseDate": "2010-07-15",
      "tmdbRating": 8.374
    }
  ],
  "page": 0, "size": 20, "totalElements": 12, "totalPages": 1,
  "first": true, "last": true
}
```

```bash
curl http://54.180.109.123/api/movies/27205
```

```jsonc
{
  "tmdbId": 27205,
  "title": "인셉션",
  "runtime": 148,
  "tmdbRating": 8.4,      // TMDB 평점
  "averageRating": 9.0,   // 우리 회원들의 평균 평점
  "reviewCount": 1
}
```

```bash
curl http://54.180.109.123/api/movies/popular
```

```jsonc
[
  { "rank": 1, "tmdbId": 27205, "title": "인셉션",   "viewCount": 5 },
  { "rank": 2, "tmdbId": 603,   "title": "매트릭스", "viewCount": 2 }
]
```

리뷰 작성은 인증이 필요하다.

```bash
# 1) 회원가입
curl -X POST http://54.180.109.123/api/members/signup \
  -H 'Content-Type: application/json' \
  -d '{"email":"me@example.com","password":"pass1234","nickname":"관람객"}'

# 2) 로그인 → accessToken 획득
curl -X POST http://54.180.109.123/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"me@example.com","password":"pass1234"}'

# 3) 리뷰 작성
curl -X POST http://54.180.109.123/api/movies/27205/reviews \
  -H 'Authorization: Bearer {accessToken}' \
  -H 'Content-Type: application/json' \
  -d '{"rating":9,"content":"몇 번을 봐도 새롭습니다."}'
```

---

## 아키텍처

```mermaid
flowchart LR
    Client["클라이언트"]

    subgraph EC2["AWS EC2 t3.micro · 서울 리전"]
        App["Spring Boot 3.5<br/>메모리 한도 512MB"]
        MySQL[("MySQL 8.0<br/>400MB")]
        Redis[("Redis 7<br/>96MB")]
    end

    TMDB["TMDB API"]

    Client -->|"HTTP :80"| App
    App -->|"JPA"| MySQL
    App -->|"캐시 · 조회수 랭킹"| Redis
    App -->|"RestClient<br/>연결 3s / 읽기 5s"| TMDB
```

MySQL·Redis 포트는 외부에 열지 않는다. 컨테이너 사이에서만 통신한다.

### 영화 상세 조회 흐름

캐시 → DB → 외부 API 순으로 내려가며, 한 번 가져온 영화는 우리 DB에 남는다.

```mermaid
sequenceDiagram
    participant C as 클라이언트
    participant A as MovieService
    participant R as Redis
    participant D as MySQL
    participant T as TMDB

    C->>A: GET /api/movies/27205
    A->>R: movieDetail::27205 조회
    alt 캐시 적중
        R-->>A: 저장된 응답 (약 10ms)
    else 캐시 없음
        A->>D: findByTmdbId(27205)
        alt DB 에 있음
            D-->>A: Movie
        else DB 에 없음
            A->>T: GET /movie/27205
            T-->>A: 영화 정보
            A->>D: 저장 (get-or-create)
        end
        A->>R: 캐시 저장 (TTL 10분)
    end
    A->>R: 조회수 +1 (Sorted Set)
    A-->>C: MovieDetailResponse
```

### 배포 파이프라인

```mermaid
flowchart LR
    P["git push<br/>main"] --> CI

    subgraph CI["CI (ci.yml)"]
        direction TB
        T["테스트 100개<br/>+ JaCoCo"] --> M["마이그레이션 검증<br/>실제 MySQL 8"]
        T --> B["Docker 이미지<br/>빌드 검증"]
    end

    CI -->|"성공한 커밋만"| CD

    subgraph CD["CD (cd.yml)"]
        direction TB
        I["이미지 빌드"] --> G["GHCR 업로드"] --> S["EC2 SSH<br/>컨테이너 교체"] --> H["/api/health<br/>200 확인"]
    end
```

무거운 Gradle 빌드는 GitHub 러너에서 한다. EC2(RAM 1GB)에서 빌드하면 메모리가 부족해
배포 도중 서버가 멈춘다.

---

## 기술 스택

| 영역 | 기술 | 선택 이유 |
|------|------|-----------|
| 언어 / 프레임워크 | Java 21, Spring Boot 3.5.16 | |
| 영속성 | Spring Data JPA (Hibernate 6.6) | |
| DB | MySQL 8.0 (로컬 개발은 H2) | |
| 스키마 관리 | Flyway | `ddl-auto` 대신 버전이 붙은 SQL 로 관리 |
| 캐시 · 랭킹 | Redis 7 (Lettuce) | 캐시와 Sorted Set 랭킹 |
| 인증 | Spring Security 6 + JWT (jjwt 0.12) | 무상태 인증 |
| 외부 API | TMDB + `RestClient` | Spring 6.1의 동기식 HTTP 클라이언트 |
| 테스트 | JUnit 5, Mockito, AssertJ, MockMvc, JaCoCo | |
| 빌드 · 인프라 | Gradle 8.14, Docker, Docker Compose, GitHub Actions, AWS EC2 | |

---

## 핵심 구현과 트러블슈팅

개발·배포 중 실제로 부딪힌 문제와 해결 과정이다. 수치는 모두 직접 측정한 값이다.

| # | 문제 | 결과 |
|---|------|------|
| [1](#1-리뷰-목록-조회의-n1) | 리뷰 목록 조회의 N+1 | 쿼리 N+1 → **2개** |
| [2](#2-반복-조회를-redis-로-캐싱) | 반복 조회 비용 | 1.309s → **0.0098s (133배)** |
| [3](#3-캐시가-오래된-값을-돌려주는-문제) | 리뷰를 달아도 평점이 안 바뀜 | 캐시 무효화 + 프록시 함정 |
| [4](#4-redis-가-죽으면-서비스가-멈춘다) | Redis 장애가 전체 장애로 | 무한 대기 → **1초 후 DB로 우회** |
| [5](#5-외부-api-의-결측값) | 미개봉작 검색 시 500 | 실제 응답 확인 후 방어 |
| [6](#6-수정-응답의-updatedat-이-갱신되지-않음) | 수정 응답의 `updatedAt` 불일치 | flush 시점 이해 |
| [7](#7-동시-요청으로-유니크-제약-충돌) | 동시 요청 시 유니크 제약 충돌 | DB 제약을 신호로 활용 |
| [8](#8-로컬은-통과했는데-ci-가-실패) | 로컬 통과, CI 실패 | 실행 권한 누락 |
| [9](#9-도커-이미지에-같은-파일이-두-번) | 이미지에 같은 파일이 두 번 | 560MB → **423MB** |
| [10](#10-배포-중-디스크-98) | 배포 중 디스크 98% | 이미지 정리 정책 수정 |
| [11](#11-이미-운영-중인-db-에-flyway-도입) | 운영 중인 DB 에 Flyway 도입 | baseline 으로 무중단 전환 |

### 1. 리뷰 목록 조회의 N+1

`@ManyToOne` 의 기본값은 `EAGER` 다. 리뷰 20개를 조회하면 작성자를 가져오려고
**쿼리가 21번** 나간다. `LAZY` 로 바꿔도 응답에 닉네임이 필요하므로 결국 같은 문제가 남는다.

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)   // 기본값 EAGER 를 반드시 끈다
@JoinColumn(name = "member_id", nullable = false)
private Member member;
```

```java
@EntityGraph(attributePaths = {"member", "movie"})     // 필요한 조회에서만 join 으로 당겨온다
Page<Review> findByMovieId(Long movieId, Pageable pageable);
```

**확인** — SQL 로그 실측. 리뷰 2건 + 작성자 2명 조회에 쿼리 2개.

```sql
select count(*) from movie where id = ?                    -- 영화 존재 확인
select r.*, m2.* from review r
  join movie  m1 on m1.id = r.movie_id
  join member m2 on m2.id = r.member_id                    -- @EntityGraph 가 만든 join
where m1.id = ? order by r.created_at desc fetch first ? rows only
```

테스트로도 고정해 두었다. 영속성 컨텍스트를 비운 뒤에도 프록시가 아닌 실제 객체여야 한다.

```java
entityManager.flush();
entityManager.clear();

Page<Review> reviews = reviewRepository.findByMovieId(movie.getId(), PageRequest.of(0, 10));

assertThat(Hibernate.isInitialized(reviews.getContent().get(0).getMember())).isTrue();
```

### 2. 반복 조회를 Redis 로 캐싱

영화 정보는 거의 바뀌지 않는데 매 요청마다 DB를 3번(영화 조회·평균 평점·리뷰 수) 때리고 있었다.

```java
@Cacheable(cacheNames = CacheConfig.MOVIE_DETAIL, key = "#tmdbId")
public MovieDetailResponse findDetail(long tmdbId) { ... }
```

**확인** — 배포 서버 실측.

| | 소요 시간 | 실행된 SQL |
|---|---|---|
| 1회차 (TMDB 호출 + DB 저장) | 1.309s | 4건 |
| 2회차 (캐시 적중) | **0.0098s** | **0건** |

저장된 값은 `redis-cli` 로 바로 읽을 수 있다.

```
> GET movieDetail::27205
{"tmdbId":27205,"title":"인셉션","releaseDate":"2010-07-15","runtime":148,...}
> TTL movieDetail::27205
599
```

기본 직렬화(JDK)는 `record` 에 `Serializable` 을 요구하고 사람이 읽을 수 없다.
JSON 직렬화로 바꾸되, **캐시별로 역직렬화 타입을 고정**했다.
JSON 안에 클래스명을 심는 다형성 타이핑은 `record` 가 `final` 이라 동작하지 않고,
역직렬화 취약점의 원인이 되기도 한다.

```java
CacheConfig.MOVIE_DETAIL, base
        .entryTtl(Duration.ofMinutes(10))
        .serializeValuesWith(jsonPair(mapper, type(mapper, MovieDetailResponse.class)))
```

### 3. 캐시가 오래된 값을 돌려주는 문제

영화 상세 응답에는 `averageRating`, `reviewCount` 가 들어간다. 누가 리뷰를 달면
캐시에 남은 값이 곧바로 낡은 값이 된다.

리뷰 작성·수정·삭제 시 해당 영화의 캐시를 지우되, **무효화 담당을 별도 Bean 으로 분리**했다.

```java
@Component
public class MovieCacheEvictor {

    @CacheEvict(cacheNames = CacheConfig.MOVIE_DETAIL, key = "#tmdbId")
    public void evictDetail(long tmdbId) { }
}
```

`@CacheEvict` 는 스프링 프록시가 가로채서 동작한다.
**같은 클래스 안에서 `this.evictDetail(...)` 로 호출하면 프록시를 거치지 않아 조용히 무시된다**
(self-invocation). 어노테이션은 붙어 있는데 아무 일도 일어나지 않고 에러도 나지 않는다.
별도 Bean 으로 두면 반드시 프록시를 거치므로 구조적으로 이 문제가 생기지 않는다.

조회수 집계를 `@Cacheable` 메서드 **바깥**(컨트롤러)에서 하는 것도 같은 맥락이다.
캐시가 적중하면 메서드 본문이 실행되지 않으므로, 안에 넣으면 2회차부터 집계가 누락된다.

```java
MovieDetailResponse response = movieService.findDetail(tmdbId);
moviePopularityService.increaseViewCount(tmdbId);   // 캐시 적중과 무관하게 집계
```

**확인** — 캐시가 실제로 쓰이는지, 무효화가 되는지 양쪽 모두 테스트로 고정했다.

```java
// 서비스를 거치지 않고 DB 에만 리뷰를 넣는다 → 캐시는 이 변화를 모른다
reviewRepository.save(Review.create(movie, moon, 10, "직접 넣은 리뷰"));
mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
        .andExpect(jsonPath("$.reviewCount").value(0));   // 캐시 적중 증명

// API 로 리뷰를 작성하면 캐시가 지워진다
mockMvc.perform(post("/api/movies/{tmdbId}/reviews", MATRIX) ... );
mockMvc.perform(get("/api/movies/{tmdbId}", MATRIX))
        .andExpect(jsonPath("$.reviewCount").value(1));   // 무효화 증명
```

### 4. Redis 가 죽으면 서비스가 멈춘다

`docker stop` 으로 Redis 를 실제로 내려보니 **인기 목록 API 가 응답하지 않았다.**

원인은 두 가지였다.

**(1) 스프링 기본 동작은 캐시 예외를 그대로 던진다.** DB 는 멀쩡한데 조회가 전부 500 이 된다.

```java
@Override
public CacheErrorHandler errorHandler() {
    return new CacheErrorHandler() {
        @Override
        public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
            log.warn("캐시 조회 실패, 원본에서 가져온다: cache={} key={}", cache.getName(), key);
        }
        // put / evict / clear 도 동일하게 삼킨다
    };
}
```

**(2) Redis 타임아웃을 설정하지 않았다.** TMDB 에는 타임아웃을 걸어두고 Redis 에는 빠뜨렸다.
Lettuce 는 연결이 끊기면 명령을 큐에 넣고 **기본 60초**까지 기다린다.

```yaml
spring:
  data:
    redis:
      connect-timeout: 1s
      timeout: 1s
```

**확인** — Redis 를 내린 상태에서 전 엔드포인트 측정. `ERROR` 로그 0건.

| 엔드포인트 | 수정 전 | 수정 후 |
|---|---|---|
| `/api/movies/popular` | **무한 대기** | `200` · 1.01s |
| `/api/movies/{id}` | 3.8s | `200` · 3.8s |
| `/api/movies?query=` | 2.2s | `200` · 2.2s |
| `/api/health` | 0.002s | `200` · 0.002s |

Redis 를 다시 올리자 별도 조치 없이 0.0055s 로 복구됐다.

> 이 경험에서 얻은 규칙: **외부 의존성에는 예외 없이 타임아웃을 건다.** DB, 외부 API, 캐시 전부.

### 5. 외부 API 의 결측값

DTO 를 설계하기 전에 TMDB 응답을 직접 호출해 확인했고, 그 과정에서 함정을 찾았다.

| 필드 | 실제 값 | 그대로 두면 |
|---|---|---|
| `release_date` | `""` (미개봉작) | `LocalDate` 파싱 실패 → **500** |
| `poster_path` | `null` | NPE 위험 |
| `overview` | `""` | 화면 깨짐 |

`id=1647338 "Untitled"`, `id=1184696 "본드 26"` 등이 실제 사례다.
**외부에서 오는 값은 생긴 그대로 받고, 변환은 우리가 통제한다.**

```java
String releaseDate,   // LocalDate 가 아니라 String 으로 받는다
```

```java
public static LocalDate toLocalDate(String value) {
    if (value == null || value.isBlank()) return null;
    try { return LocalDate.parse(value); }
    catch (DateTimeParseException e) { return null; }
}
```

외부 API 의 오류도 이 경계에서 우리 에러코드로 번역한다. `MovieService` 는
`RestClientException` 이 무엇인지 몰라도 된다.

| TMDB 응답 | 우리 응답 |
|---|---|
| `404` | `404 V001` 영화를 찾을 수 없습니다 |
| `5xx` | `502 V003` 상류 서버 오류 |
| 연결 실패 / 타임아웃 | `503 V002` 일시적 장애 |

### 6. 수정 응답의 `updatedAt` 이 갱신되지 않음

리뷰를 수정하면 내용은 바뀌는데 응답의 `updatedAt` 이 옛날 값이었다.
다시 조회하면 정상이라 더 헷갈렸다.

`@LastModifiedDate` 는 **flush 시점**에 채워지는데, 그 전에 응답 DTO 를 만들고 있었다.

```java
review.update(request.rating(), request.content());

reviewRepository.flush();          // 응답 DTO 를 만들기 전에 반영시킨다

return ReviewResponse.from(review);
```

통합 테스트에 `@Transactional` 자동 롤백을 쓰지 않은 이유도 이것이다.
테스트와 서비스가 같은 트랜잭션을 공유하면 이런 flush 타이밍 문제가 가려진다.

### 7. 동시 요청으로 유니크 제약 충돌

"DB 에 없으면 TMDB 에서 받아와 저장"(get-or-create)에는 경쟁 상태가 있다.

```
요청 A: DB 확인 → 없음
요청 B: DB 확인 → 없음      ← 둘 다 "없다"고 판단
요청 A: INSERT → 성공
요청 B: INSERT → tmdb_id 유니크 제약 위반
```

서비스 코드의 `if` 문만으로는 막을 수 없다. **DB 제약이 막아준 것을 에러가 아니라 신호로 해석**한다.

```java
try {
    return movieRepository.saveAndFlush(movie);
} catch (DataIntegrityViolationException e) {
    log.info("영화 동시 저장 충돌, 기존 레코드 사용: tmdbId={}", tmdbId);
    return movieRepository.findByTmdbId(tmdbId)
            .orElseThrow(() -> new BusinessException(ErrorCode.MOVIE_NOT_FOUND));
}
```

`save` 가 아니라 `saveAndFlush` 인 이유는, 그냥 `save` 면 INSERT 가 트랜잭션 종료 시점에
나가서 이 try-catch 바깥에서 예외가 터지기 때문이다.

### 8. 로컬은 통과했는데 CI 가 실패

```
./gradlew: Permission denied
##[error]Process completed with exit code 126
```

Windows 에서 만든 `gradlew` 가 **실행 비트 없이(100644) 커밋**됐다.
Windows 에는 실행 권한 개념이 없어 로컬에서는 100% 정상이었다.

```bash
git update-index --chmod=+x gradlew   # 100644 → 100755
```

로컬 테스트 100개가 전부 통과하는데도 **리눅스에서는 빌드조차 되지 않는** 상태였다.
CI 없이 바로 배포했다면 서버에서 같은 오류를 만났을 것이다.

### 9. 도커 이미지에 같은 파일이 두 번

```
72.1MB  RUN /bin/sh -c chown spring:spring app.jar      ← jar 가 통째로 복제됨
72.1MB  COPY /build/build/libs/*.jar app.jar
```

Docker 는 레이어마다 변경된 파일을 통째로 다시 저장한다.
`COPY` 로 넣은 72MB jar 의 소유자를 `RUN chown` 으로 바꾸면 같은 파일이 한 벌 더 쌓인다.

```dockerfile
COPY --from=builder --chown=spring:spring /build/build/libs/*.jar app.jar
```

**확인** — 이미지 크기 560MB → **423MB**.

### 10. 배포 중 디스크 98%

```
/dev/root  6.7G  6.5G  192M  98% /
```

배포 과정에서는 새 이미지를 받은 뒤 교체하므로 **앱 이미지가 잠시 2개 공존**한다.
정리 명령에 걸어둔 필터가 문제였다.

```bash
docker image prune -af --filter "until=72h"   # 같은 날 만든 이전 버전이 남는다
docker image prune -af                        # 수정: 실행 중인 이미지는 -a 로도 지워지지 않는다
```

여기에 EBS 볼륨을 8GB → 16GB 로 확장했다(월 약 $0.7 추가).
`growpart` 로 파티션을, `resize2fs` 로 파일시스템을 온라인 확장해 **무중단**으로 처리했다.

### 11. 이미 운영 중인 DB 에 Flyway 도입

`ddl-auto: update` 를 Flyway 로 바꾸려는데, 운영 DB 에는 이미 Hibernate 가 만든 테이블과
데이터가 있었다. Flyway 는 **이력 테이블이 없는 비어 있지 않은 스키마**를 만나면 실행을 거부한다.

`V1__init.sql` 은 운영 DB 의 실제 스키마(`SHOW CREATE TABLE`)를 떠서 작성하고,
현재 상태를 V1 로 간주하게 해 **데이터를 그대로 둔 채** 전환했다.

```yaml
flyway:
  baseline-on-migrate: true
  baseline-version: 1     # V1__init.sql 을 건너뛰고 V2 부터 적용
```

이때 `role` 컬럼이 `varchar` 가 아니라 **MySQL `ENUM`** 이라는 것도 알게 됐다.
Hibernate 는 `@Enumerated(STRING)` 을 MySQL 에서 `enum('ADMIN','USER')` 로 만든다.
마이그레이션을 `varchar(20)` 으로 썼다면 `ddl-auto: validate` 에서 기동이 실패했을 것이다.

**확인** — 배포 로그.

```
Schema history table `moviereview`.`flyway_schema_history` does not exist yet
Creating Schema History table with baseline ...
Successfully baselined schema with version: 1
Schema `moviereview` is up to date. No migration necessary.
Started MovieReviewApiApplication in 15.211 seconds
```

기존 데이터(회원 1 · 영화 2 · 리뷰 1)는 그대로 유지됐다.

---

## API 명세

| 기능 | Method | URL | 인증 |
|------|--------|-----|------|
| 회원가입 | POST | `/api/members/signup` | ❌ |
| 회원 조회 | GET | `/api/members/{memberId}` | ✅ |
| 로그인 | POST | `/api/auth/login` | ❌ |
| 내 정보 | GET | `/api/auth/me` | ✅ |
| 영화 검색 | GET | `/api/movies?query=&page=` | ❌ |
| 영화 상세 | GET | `/api/movies/{tmdbId}` | ❌ |
| 인기 영화 | GET | `/api/movies/popular?limit=` | ❌ |
| 리뷰 작성 | POST | `/api/movies/{tmdbId}/reviews` | ✅ |
| 리뷰 목록 | GET | `/api/movies/{tmdbId}/reviews` | ❌ |
| 리뷰 수정 | PUT | `/api/reviews/{reviewId}` | ✅ 본인 |
| 리뷰 삭제 | DELETE | `/api/reviews/{reviewId}` | ✅ 본인 |

영화 식별자는 **TMDB 의 id(`tmdbId`)** 로 통일했다. 검색 결과의 id 를 그대로 상세 조회·리뷰 작성에
쓸 수 있고, 우리 DB 의 내부 PK 는 외부에 노출하지 않는다.
상세 조회나 리뷰 작성 시 우리 DB 에 없는 영화라면 TMDB 에서 받아와 자동으로 저장한다.

### 공통 규칙

- 인증: `Authorization: Bearer {accessToken}`
- 페이징: `?page=0&size=10&sort=createdAt,desc` (page 는 0부터)
  - TMDB 는 페이지를 1부터 세지만, 외부 관례는 경계에서 흡수하고 내부는 0 기준으로 통일했다

### 오류 응답

모든 오류는 같은 형식으로 내려간다. 검증 실패는 필드별 사유를 함께 준다.

```bash
curl -X POST http://54.180.109.123/api/members/signup \
  -H 'Content-Type: application/json' \
  -d '{"email":"bad","password":"s","nickname":""}'
```

```json
{
  "timestamp": "2026-09-27T19:45:12.122251362",
  "status": 400,
  "code": "C001",
  "message": "입력값이 올바르지 않습니다.",
  "errors": [
    { "field": "email",    "rejectedValue": "bad", "reason": "이메일 형식이 올바르지 않습니다." },
    { "field": "password", "rejectedValue": "s",   "reason": "비밀번호는 8자 이상 64자 이하여야 합니다." },
    { "field": "nickname", "rejectedValue": "",    "reason": "닉네임은 필수입니다." }
  ]
}
```

| 코드 | 상태 | 의미 |
|------|------|------|
| `C001` | 400 | 입력값 검증 실패 · 요청 본문 파싱 실패 · 파라미터 누락/타입 오류 |
| `C002` | 405 | 지원하지 않는 HTTP 메서드 |
| `M001` | 409 | 이메일 중복 |
| `M002` | 404 | 회원 없음 |
| `V001` | 404 | 영화 없음 (TMDB 에도 없음) |
| `V002` | 503 | TMDB 연결 실패 / 타임아웃 |
| `V003` | 502 | TMDB 응답 오류 |
| `R001` | 404 | 리뷰 없음 |
| `R002` | 409 | 같은 영화에 리뷰 중복 |
| `R003` | 403 | 본인이 작성한 리뷰가 아님 |
| `A001` | 401 | 로그인 실패 |
| `A002` / `A003` | 401 | 토큰 무효 / 만료 |
| `A004` | 401 | 인증 필요 |

> `A001` 은 "없는 이메일"과 "비밀번호 오류"를 구분하지 않는다.
> 구분해 주면 어떤 이메일이 가입돼 있는지 확인할 수 있어(계정 열거) 의도적으로 뭉뚱그렸다.

---

## 테스트

```bash
./gradlew test
```

커버리지 리포트는 `build/reports/jacoco/test/html/index.html` 에 생성된다.

| 클래스 | 종류 | 개수 | 검증 대상 |
|--------|------|------|-----------|
| `JwtProviderTest` | 단위 | 7 | 토큰 발급·파싱, 서명 위조·만료·짧은 키 거부 |
| `MemberServiceTest` | 단위 (Mockito) | 5 | 이메일 중복 차단, 비밀번호 암호화 저장, 권한 고정 |
| `MoviePopularityServiceTest` | 단위 (Mockito) | 6 | Sorted Set 점수 증가·순위 조회, Redis 장애 시 무해한 실패 |
| `TmdbClientTest` | 단위 (`MockRestServiceServer`) | 9 | 요청 URL 조립, 스네이크→카멜 매핑, 외부 오류의 ErrorCode 번역 |
| `ReviewRepositoryTest` | 슬라이스 (`@DataJpaTest`) | 8 | Auditing, 복합 유니크 제약, 페이징, `@EntityGraph` fetch join |
| `AuthApiTest` | 통합 (`MockMvc`) | 12 | 회원가입·로그인 전 과정, 계정 열거 방어, 토큰 위조 거부 |
| `MovieApiTest` | 통합 (`MockMvc`) | 20 | 검색·상세, 결측값 처리, get-or-create, 인기 목록 |
| `MovieCacheTest` | 통합 (`MockMvc`) | 7 | 캐시 적중, 캐시 키 분리, 리뷰 변경 시 무효화 |
| `ReviewApiTest` | 통합 (`MockMvc`) | 17 | 리뷰 CRUD, 본인 확인(403), 중복(409), 페이징·정렬 |
| `CommonApiTest` | 통합 (`MockMvc`) | 8 | 공통 오류 응답 형식, 400/404/405 처리 |
| `MovieReviewApiApplicationTests` | 컨텍스트 | 1 | 스프링 컨텍스트 기동 |
| | | **100** | 라인 94% · 분기 91% (DTO·설정 클래스 제외) |

여기에 **실제 MySQL 이 필요한 마이그레이션 검증**이 별도로 있다. 태그로 분리해 두어
평소 `./gradlew test` 는 Docker 없이 돌고, CI 에서만 MySQL 컨테이너와 함께 실행된다.

```bash
./gradlew test            # 일반 테스트 100개 (MySQL 불필요)
./gradlew migrationTest   # Flyway 마이그레이션 검증 (MySQL 필요)
```

### 테스트가 외부에 의존하지 않게 만든 방법

- `@MockitoBean` 으로 `TmdbClient` 를 대체해 **실제 TMDB 를 호출하지 않는다.**
  네트워크 상태에 따라 테스트가 흔들리지 않고 API 호출 한도도 쓰지 않는다.
  통신 계층 자체는 `TmdbClientTest` 가 `MockRestServiceServer` 로 따로 검증한다.
- `spring.cache.type=simple` 로 테스트에서는 메모리 캐시를 써서 **Redis 없이 실행**된다.
- 그래서 **CI 가 외부 비밀값 없이 돌아간다.**

### 테스트가 실제로 버그를 잡는지 확인

`ReviewService` 에서 본인 확인 3줄을 일부러 지우고 돌려봤다.

```
리뷰 CRUD API 통합 테스트 > 남의 리뷰는 삭제할 수 없다 - 403 R003 FAILED
리뷰 CRUD API 통합 테스트 > 남의 리뷰는 수정할 수 없다 - 403 R003 FAILED
17 tests completed, 2 failed
```

정확히 그 2개만 실패했다. 통합 테스트에 `@Transactional` 자동 롤백을 쓰지 않은 것도
같은 이유다. 테스트와 서비스가 트랜잭션을 공유하면 flush·커밋 타이밍 문제가 가려진다.

---

## 실행 방법

### 방법 1 — Docker Compose (앱 + MySQL + Redis 한 번에)

```bash
cp .env.example .env
```

`.env` 에 TMDB 토큰과 비밀번호를 채운 뒤:

```bash
docker compose up -d --build
```

```bash
docker compose logs -f app
docker compose down          # 중지 (DB 데이터는 볼륨에 남는다)
docker compose down -v       # 볼륨까지 삭제
```

### 방법 2 — 로컬 개발 (H2 인메모리)

```bash
./gradlew bootRun
```

`dev` 프로파일로 떠서 **MySQL 없이** 동작한다. Redis 도 없으면 캐시만 건너뛰고 정상 동작한다.
캐시까지 쓰려면:

```bash
docker run -d --name movie-review-redis -p 6379:6379 redis:7-alpine
```

기본 포트는 `8080`. H2 콘솔은 http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:moviereview`).

### TMDB 액세스 토큰

[TMDB](https://www.themoviedb.org) Settings → API 에서 **API Read Access Token** 을 발급받아
환경변수로 등록한다. 토큰은 코드나 설정 파일에 적지 않는다.

```bash
setx TMDB_ACCESS_TOKEN "발급받은_토큰"
```

등록되지 않으면 앱이 시작되지 않고 아래 메시지를 띄운다(Fail-Fast).

```
환경변수 TMDB_ACCESS_TOKEN 이 설정되지 않았습니다.
```

---

## 운영 구성

### 프로파일

| 프로파일 | DB | Redis | 용도 |
|----------|-----|-------|------|
| `dev` (기본) | H2 인메모리 | `localhost:6379` | 내 PC 개발. 아무것도 설치하지 않아도 뜬다 |
| `prod` | MySQL (환경변수) | 환경변수 | Docker Compose · 실제 서버 |

### 환경변수 (`prod`)

| 변수 | 설명 | 기본값 |
|------|------|--------|
| `TMDB_ACCESS_TOKEN` | TMDB Read Access Token | **필수** |
| `DB_USERNAME` / `DB_PASSWORD` | MySQL 계정 | **필수** |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | MySQL 접속 정보 | `localhost` / `3306` / `moviereview` |
| `REDIS_HOST` / `REDIS_PORT` | Redis 접속 정보 | `localhost` / `6379` |
| `JWT_SECRET` | JWT 서명 키 (Base64, 32바이트 이상) | 개발용 기본값 있음 |

계정 정보에는 기본값을 두지 않았다. 기본값이 있으면 그 값으로 운영에 뜨는 사고가 난다.

### 컨테이너

| 서비스 | 메모리 한도 | 비고 |
|--------|------------|------|
| `app` | 512MB | 멀티 스테이지 빌드(JDK 빌드 → JRE 실행), 비 root 사용자 |
| `mysql` | 400MB | `innodb-buffer-pool-size=64M`, 볼륨으로 데이터 유지 |
| `redis` | 96MB | `maxmemory 64mb`, `allkeys-lru` |

RAM 1GB 인스턴스라 스왑 2GB 를 함께 잡았다. 앱 컨테이너에는 `-XX:MaxRAMPercentage=75.0` 을
주어 JVM 이 **컨테이너 한도를 인식**하게 했다. 이 설정이 없으면 JVM 이 호스트 전체 메모리를
기준으로 힙을 잡았다가 컨테이너 한도를 넘는 순간 OOMKilled 로 강제 종료된다.

앱은 MySQL·Redis 가 **healthy 상태가 된 뒤에** 시작한다. `depends_on` 만으로는
"컨테이너가 떴다"까지만 보장되고 "접속을 받을 준비가 됐다"는 보장되지 않는다.

```yaml
depends_on:
  mysql:
    condition: service_healthy
```

`ENTRYPOINT` 에 `exec` 를 붙여 자바가 PID 1 을 갖게 했다. 그래야 `docker stop` 의 종료 신호가
자바에 직접 전달되어 `server.shutdown: graceful` 이 실제로 동작한다.

### 스키마 관리 (Flyway)

`ddl-auto: update` 는 편하지만 **어떤 SQL 이 실행될지 배포 전에 확인할 수 없고**,
컬럼 삭제·이름 변경을 처리하지 못하며, 여러 서버가 동시에 뜨면 충돌한다.

스키마는 `src/main/resources/db/migration` 의 버전 붙은 SQL 로 관리한다.

| 환경 | 스키마 생성 | Hibernate |
|------|------------|-----------|
| `dev` · 테스트 (H2) | `create-drop` | 자동 생성 |
| `prod` (MySQL) | **Flyway** | **`validate`** |
| CI | 실제 MySQL 8 에 Flyway 적용 | `validate` |

운영에서 `ddl-auto: validate` 를 쓰므로, 엔티티에 필드를 추가하고 마이그레이션을 빠뜨리면
**앱이 시작되지 않는다.** 잘못된 스키마로 서비스가 뜨는 일을 구조적으로 막는다.

H2 는 MySQL 전용 문법(`ENUM`, `ENGINE=InnoDB`)을 실행할 수 없어 개발·테스트에서는 Flyway 를 쓰지 않는다.
대신 CI 에서 **진짜 MySQL 8 컨테이너**에 마이그레이션을 적용하고 엔티티와 대조한다.
로컬 테스트는 Docker 없이 빠르게 돌면서도 마이그레이션 정확성은 보장된다.

#### 이미 운영 중인 DB 에 도입하기

운영 DB 에는 Hibernate 가 만든 테이블이 이미 있었다. 비어 있지 않은 스키마에 이력 테이블이 없으면
Flyway 는 실행을 거부한다.

```yaml
flyway:
  baseline-on-migrate: true
  baseline-version: 1     # 현재 상태를 V1 로 간주 → V1__init.sql 을 건너뛰고 V2 부터 적용
```

`V1__init.sql` 은 **운영 DB 의 실제 스키마를 그대로 떠서** 작성했다.
새 환경에서는 V1 이 처음부터 실행되고, 기존 운영 DB 에서는 baseline 으로 건너뛴다.
Hibernate 가 자동 생성하던 난수 제약 이름(`UKmbmcqelty0fbrvxp1q58dn57t`)은
읽을 수 있는 이름(`uk_member_email`)으로 바꿨다. 오류 로그에서 원인을 바로 알 수 있다.

### CI / CD

**CI** (`.github/workflows/ci.yml`) — `main` push 와 PR 에서 실행

1. **빌드 및 테스트** — JDK 21, 테스트 100개 + JaCoCo, 결과를 PR 화면에 표로 표시
2. **마이그레이션 검증** — MySQL 8 서비스 컨테이너에 Flyway 를 적용하고 엔티티 매핑과 대조
3. **Docker 이미지 빌드 검증** — 만들어 보기만 하고 푸시하지 않음

2·3 은 테스트 통과 시에만 실행된다.

**CD** (`.github/workflows/cd.yml`) — **CI 가 성공으로 끝난 커밋만** 배포 (`workflow_run` 트리거)

1. 이미지를 빌드해 GHCR 에 업로드
2. EC2 에 SSH 접속 → 새 이미지로 컨테이너 교체 → 사용하지 않는 이미지 정리
3. `/api/health` 가 200 을 줄 때까지 확인 (최대 3분, 실패 시 워크플로 실패)

저장소 변수 `DEPLOY_ENABLED=true` 일 때만 동작한다.
GHCR 인증은 `GITHUB_TOKEN` 을 써서 별도 PAT 이 필요 없다.
설정 절차는 [docs/DEPLOY.md](docs/DEPLOY.md) 참고.

### 캐시 설계

| 캐시 | 키 | TTL | 무효화 시점 |
|------|----|-----|------------|
| `movieSearch` | `{검색어}:{페이지}` | 1시간 | TTL 만료 |
| `movieDetail` | `{tmdbId}` | 10분 | 해당 영화의 리뷰 작성·수정·삭제 시 |

TTL 은 최후의 안전장치다. 무효화 로직에 버그가 있어도 최대 10분이면 스스로 정상화된다.

키에 구분자(`:`)를 넣은 이유는, `#query + #page` 로 이으면 `("인셉션1", 0)` 과 `("인셉션", 10)`
이 둘 다 `"인셉션10"` 이 되어 서로 다른 검색이 같은 캐시를 공유하기 때문이다.

### 조회수 랭킹

`movie:popular` 키에 **Redis Sorted Set** 으로 관리한다.

```
ZINCRBY   movie:popular 1 27205           # 조회 시 점수 +1          O(log N)
ZREVRANGE movie:popular 0 9 WITHSCORES    # 상위 10개 조회           O(log N + 10)
```

RDB 로 하면 조회할 때마다 `UPDATE ... SET view_count = view_count + 1` 이 발생해
인기 영화일수록 같은 행에 쓰기가 몰린다. Sorted Set 은 항상 정렬된 상태를 유지하므로
조회 시 정렬 비용이 없다.

---

## 패키지 구조

```
com.qdcore.moviereview
├── member/     회원 (엔티티 · 가입 · 조회)
├── auth/       인증 (로그인 · 토큰 발급)
├── movie/      영화
│   ├── client/     TmdbClient — 외부 API 통신 전담, 오류를 우리 ErrorCode 로 번역
│   ├── config/     TmdbProperties, RestClient 설정
│   └── ...         domain · repository · service · controller
├── review/     리뷰 · 평점
└── global/
    ├── config/     Security, JpaAuditing, PasswordEncoder, Cache, RedisCache
    ├── dto/        PageResponse
    ├── entity/     BaseTimeEntity
    ├── exception/  ErrorCode, BusinessException, GlobalExceptionHandler
    ├── security/   JwtProvider, JwtAuthenticationFilter, MemberPrincipal
    └── web/        HealthController
```

외부 API 의 예외는 `movie/client` 안에서 끝난다. `MovieService` 는 `RestClientException` 이
무엇인지 몰라도 되고, TMDB 를 다른 서비스로 교체해도 바깥 코드는 바뀌지 않는다.

---

## 진행 상황

- [x] 1. 기획 · 설계
- [x] 2. 프로젝트 생성 (Gradle · 의존성 · 기본 구조)
- [x] 3. 회원 / 인증 (JWT) → 리뷰 CRUD
- [x] 3.5 테스트 코드 (단위 · 슬라이스 · 통합) + JaCoCo
- [x] 4. TMDB 연동 + Redis 캐싱 + 검색 · 페이징 + 인기 영화
- [x] 5. MySQL 전환 · Docker · Compose · GitHub Actions · AWS EC2 배포
- [x] Flyway 스키마 마이그레이션 (`ddl-auto: update` 대체)
- [ ] 도메인 + HTTPS (Nginx + Let's Encrypt)

기획 문서는 [PROJECT_OVERVIEW.md](PROJECT_OVERVIEW.md), 배포 절차는 [docs/DEPLOY.md](docs/DEPLOY.md) 참고.
