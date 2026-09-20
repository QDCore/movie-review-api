# 🎬 MovieReview API

[![CI](https://github.com/QDCore/movie-review-api/actions/workflows/ci.yml/badge.svg)](https://github.com/QDCore/movie-review-api/actions/workflows/ci.yml)

영화 리뷰 커뮤니티 백엔드 REST API.
회원이 TMDB 기반 영화 정보를 검색하고, 영화별로 리뷰·평점을 남긴다.

> 신입 백엔드 포트폴리오 프로젝트. 기획 문서는 [PROJECT_OVERVIEW.md](PROJECT_OVERVIEW.md) 참고.

## 배포 주소

AWS EC2(서울 리전)에서 Docker Compose 로 운영 중이다. `main` 에 push 하면 자동 배포된다.

```bash
curl http://54.180.109.123/api/health
curl "http://54.180.109.123/api/movies?query=inception"
curl http://54.180.109.123/api/movies/27205
curl http://54.180.109.123/api/movies/popular
```

| 구성 | 사양 |
|------|------|
| 인스턴스 | t3.micro (2 vCPU / 1GB RAM) + 스왑 2GB |
| 디스크 | 16GB gp3 — 배포 중 새 이미지와 기존 이미지가 잠시 공존하므로 8GB 로는 부족하다 |
| 컨테이너 | app(512MB) · mysql(400MB) · redis(96MB) |
| 이미지 저장소 | GitHub Container Registry (GHCR) |

## 기술 스택

| 영역 | 기술 |
|------|------|
| 언어 | Java 21 |
| 프레임워크 | Spring Boot 3.5.16 |
| DB 접근 | Spring Data JPA (Hibernate) |
| DB | MySQL 8.0 (로컬 개발: H2) |
| 캐시 | Redis (Lettuce) |
| 인증 | Spring Security + JWT |
| 외부 API | TMDB (The Movie Database) |
| 빌드 | Gradle 8.14.3 |
| 인프라 | Docker, Docker Compose, GitHub Actions |

## 실행 방법

### 사전 준비 — TMDB 액세스 토큰

영화 정보는 [TMDB](https://www.themoviedb.org) API 에서 가져온다.
Settings → API 에서 **API Read Access Token** 을 발급받아 환경변수로 등록한다.

```bash
setx TMDB_ACCESS_TOKEN "발급받은_토큰"
```

토큰은 코드나 설정 파일에 적지 않는다. 등록되지 않으면 앱이 시작되지 않고 아래 메시지를 띄운다.

```
환경변수 TMDB_ACCESS_TOKEN 이 설정되지 않았습니다.
```

### 방법 1 — Docker Compose (앱 + MySQL + Redis 한 번에)

```bash
cp .env.example .env
```

`.env` 에 TMDB 토큰과 비밀번호를 채운 뒤:

```bash
docker compose up -d --build
```

MySQL 이 준비될 때까지 기다렸다가 앱이 뜬다(`healthcheck` + `depends_on`).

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

기본 포트는 `8080`.

- 상태 확인: http://localhost:8080/api/health
- H2 콘솔: http://localhost:8080/h2-console (JDBC URL: `jdbc:h2:mem:moviereview`)

## 빌드 / 테스트

```bash
./gradlew build
```

테스트만 실행하고 커버리지 리포트를 만들려면:

```bash
./gradlew test
```

리포트는 `build/reports/jacoco/test/html/index.html` 에 생성된다.

### 테스트 구성

| 클래스 | 종류 | 검증 대상 |
|--------|------|-----------|
| `JwtProviderTest` | 단위 | 토큰 발급·파싱, 서명 위조·만료·짧은 키 거부 |
| `MemberServiceTest` | 단위 (Mockito) | 이메일 중복 차단, 비밀번호 암호화 후 저장, 권한 고정 |
| `ReviewRepositoryTest` | 슬라이스 (`@DataJpaTest`) | Auditing, 복합 유니크 제약, 페이징, `@EntityGraph` fetch join |
| `AuthApiTest` | 통합 (`MockMvc`) | 회원가입·로그인 전 과정, 계정 열거 방어, 토큰 위조 거부 |
| `ReviewApiTest` | 통합 (`MockMvc`) | 리뷰 CRUD, 본인 확인(403), 중복(409), 페이징·정렬 |
| `CommonApiTest` | 통합 (`MockMvc`) | 공통 오류 응답 형식, 400/404/405 처리 |
| `TmdbClientTest` | 단위 (`MockRestServiceServer`) | 요청 URL 조립, 스네이크→카멜 매핑, 외부 오류의 ErrorCode 번역 |
| `MovieApiTest` | 통합 (`MockMvc` + mock 클라이언트) | 검색·상세, 결측값 처리, get-or-create, 인기 목록, 파라미터 검증 |
| `MovieCacheTest` | 통합 (`MockMvc`) | 캐시 적중, 캐시 키 분리, 리뷰 작성·수정·삭제 시 무효화 |
| `MoviePopularityServiceTest` | 단위 (Mockito) | Sorted Set 점수 증가·순위 조회, Redis 장애 시 무해한 실패 |

현재 **100개 테스트 / 라인 커버리지 94%, 분기 커버리지 91%** (DTO·설정 클래스 제외).

> 통합 테스트는 `@MockitoBean` 으로 `TmdbClient` 를 가짜로 바꿔 **실제 TMDB 를 호출하지 않는다.**
> 네트워크 상태에 따라 테스트가 흔들리지 않고, API 호출 한도도 소모하지 않는다.
> 대신 `TmdbClientTest` 가 `MockRestServiceServer` 로 통신 계층 자체를 검증한다.

## 패키지 구조

```
com.qdcore.moviereview
├── member/     회원 (엔티티 · 가입 · 조회)
├── auth/       인증 (로그인 · 토큰 발급)
├── movie/      영화
│   ├── client/     TmdbClient (외부 API 통신 전담)
│   ├── config/     TmdbProperties, RestClient 설정
│   └── ...         domain · repository · service · controller
├── review/     리뷰 · 평점
└── global/
    ├── config/     SecurityConfig, JpaAuditingConfig, PasswordEncoderConfig
    ├── dto/        PageResponse
    ├── entity/     BaseTimeEntity
    ├── exception/  ErrorCode, BusinessException, GlobalExceptionHandler
    ├── security/   JwtProvider, JwtAuthenticationFilter, MemberPrincipal
    └── web/        HealthController
```

## API 명세

| 기능 | Method | URL | 인증 | 상태 |
|------|--------|-----|------|------|
| 회원가입 | POST | `/api/members/signup` | ❌ | ✅ |
| 회원 조회 | GET | `/api/members/{memberId}` | ✅ | ✅ |
| 로그인 | POST | `/api/auth/login` | ❌ | ✅ |
| 내 정보 | GET | `/api/auth/me` | ✅ | ✅ |
| 영화 검색 | GET | `/api/movies?query=&page=` | ❌ | ✅ |
| 영화 상세 | GET | `/api/movies/{tmdbId}` | ❌ | ✅ |
| 인기 영화 | GET | `/api/movies/popular?limit=` | ❌ | ✅ |
| 리뷰 작성 | POST | `/api/movies/{tmdbId}/reviews` | ✅ | ✅ |
| 리뷰 목록 | GET | `/api/movies/{tmdbId}/reviews` | ❌ | ✅ |
| 리뷰 수정 | PUT | `/api/reviews/{reviewId}` | ✅ 본인 | ✅ |
| 리뷰 삭제 | DELETE | `/api/reviews/{reviewId}` | ✅ 본인 | ✅ |

> 영화 식별자는 **TMDB 의 id(`tmdbId`)** 로 통일했다. 검색 결과의 id 를 그대로 상세 조회·리뷰 작성에 쓸 수 있고,
> 우리 DB 의 내부 PK 는 외부에 노출하지 않는다.
> 상세 조회나 리뷰 작성 시 우리 DB 에 없는 영화라면 TMDB 에서 받아와 자동으로 저장한다.

### 응답 규칙

- 인증: `Authorization: Bearer {accessToken}`
- 페이징: `?page=0&size=10&sort=createdAt,desc` (page 는 0부터)
- 오류 응답은 전부 동일한 형식

```json
{
  "timestamp": "2026-09-19T08:15:23.65",
  "status": 403,
  "code": "R003",
  "message": "본인이 작성한 리뷰만 수정하거나 삭제할 수 있습니다.",
  "errors": []
}
```

| 코드 | 상태 | 의미 |
|------|------|------|
| `C001` | 400 | 입력값 검증 실패 (`errors` 에 필드별 사유) |
| `C002` | 405 | 지원하지 않는 HTTP 메서드 |
| `M001` | 409 | 이메일 중복 |
| `M002` | 404 | 회원 없음 |
| `V001` | 404 | 영화 없음 (TMDB 에도 없음) |
| `V002` | 503 | TMDB 연결 실패 / 타임아웃 |
| `V003` | 502 | TMDB 응답 오류 |
| `R001` | 404 | 리뷰 없음 |
| `R002` | 409 | 같은 영화에 리뷰 중복 |
| `R003` | 403 | 본인 리뷰 아님 |
| `A001` | 401 | 로그인 실패 |
| `A002` / `A003` | 401 | 토큰 무효 / 만료 |
| `A004` | 401 | 인증 필요 |

## 실행 환경 (프로파일)

| 프로파일 | DB | Redis | 용도 |
|----------|-----|-------|------|
| `dev` (기본) | H2 인메모리 | `localhost:6379` | 내 PC 개발. 아무것도 설치하지 않아도 뜬다 |
| `prod` | MySQL (환경변수) | 환경변수 | Docker Compose · 실제 서버 |

프로파일은 `SPRING_PROFILES_ACTIVE` 로 지정한다. 지정하지 않으면 `dev` 다.

### 필요한 환경변수 (`prod`)

| 변수 | 설명 | 기본값 |
|------|------|--------|
| `TMDB_ACCESS_TOKEN` | TMDB Read Access Token | **필수** |
| `DB_USERNAME` / `DB_PASSWORD` | MySQL 계정 | **필수** |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | MySQL 접속 정보 | `localhost` / `3306` / `moviereview` |
| `REDIS_HOST` / `REDIS_PORT` | Redis 접속 정보 | `localhost` / `6379` |
| `JWT_SECRET` | JWT 서명 키 (Base64, 32바이트 이상) | 개발용 기본값 있음 |

## 컨테이너 구성

```
docker-compose.yml
├── app     멀티 스테이지 빌드 (JDK 로 빌드 → JRE 로 실행)
│           비 root 사용자로 실행, MaxRAMPercentage 로 컨테이너 메모리 인식
├── mysql   8.0, utf8mb4, 볼륨으로 데이터 유지, healthcheck
└── redis   7-alpine, healthcheck
```

앱은 두 컨테이너가 **healthy 상태가 된 뒤에** 시작한다.
`depends_on` 만으로는 "컨테이너가 떴다"까지만 보장되고 "접속을 받을 준비가 됐다"는 보장되지 않는다.

## CI / CD

```
git push → CI(테스트 + 이미지 빌드 검증) → CD(이미지 업로드 → EC2 교체 → 헬스 체크)
```

### CI — `.github/workflows/ci.yml`

`main` push 와 PR 에서 실행된다.

1. **빌드 및 테스트** — JDK 21, 테스트 100개 + JaCoCo 커버리지, 결과를 PR 화면에 표로 표시
2. **Docker 이미지 빌드 검증** — 테스트 통과 시에만 실행. 만들어 보기만 하고 푸시하지 않는다

외부 비밀값 없이 실행된다. 테스트가 `@MockitoBean` 으로 외부 API 를 대체하기 때문이다.

### CD — `.github/workflows/cd.yml`

**CI 가 성공으로 끝난 커밋만** 배포된다(`workflow_run` 트리거).
테스트가 깨진 코드는 배포가 시작조차 되지 않는다.

1. 이미지를 빌드해 **GHCR**(GitHub 컨테이너 레지스트리)에 업로드
2. EC2 에 SSH 접속 → 새 이미지를 받아 컨테이너 교체
3. `/api/health` 가 200 을 줄 때까지 확인 (최대 3분)

무거운 Gradle 빌드는 GitHub 러너에서 한다. EC2(RAM 1GB)에서 빌드하면 메모리가 부족해
배포 도중 서버가 멈춘다.

저장소 변수 `DEPLOY_ENABLED=true` 일 때만 동작한다. 설정 절차는 [docs/DEPLOY.md](docs/DEPLOY.md) 참고.

## 캐시 설계

| 캐시 | 키 | TTL | 무효화 시점 |
|------|----|-----|------------|
| `movieSearch` | `{검색어}:{페이지}` | 1시간 | TTL 만료 |
| `movieDetail` | `{tmdbId}` | 10분 | 해당 영화의 리뷰 작성·수정·삭제 시 |

- 값은 **JSON으로 직렬화**한다(`redis-cli` 로 눈으로 확인 가능).
  기본값인 JDK 직렬화는 `record` 에 `Serializable` 을 요구하고 사람이 읽을 수 없다.
- 캐시별로 **역직렬화 타입을 고정**한다. JSON 안에 클래스명을 심는 방식(다형성 타이핑)은
  `record` 가 `final` 이라 동작하지 않고, 역직렬화 취약점의 원인이 되기도 한다.
- `CacheErrorHandler` 로 **캐시 장애를 삼킨다.** Redis 가 죽어도 요청은 DB 에서 처리된다.
- `spring.data.redis.timeout: 1s` — 타임아웃이 없으면 Redis 장애 시 명령 하나가
  기본 60초까지 톰캣 스레드를 붙잡는다.

### 조회수 랭킹

`movie:popular` 키에 **Redis Sorted Set** 으로 관리한다.

```
ZINCRBY movie:popular 1 27205        # 조회 시 점수 +1        O(log N)
ZREVRANGE movie:popular 0 9 WITHSCORES  # 상위 10개 조회      O(log N + 10)
```

RDB 로 하면 조회할 때마다 `UPDATE ... SET view_count = view_count + 1` 이 발생해
인기 영화일수록 같은 행에 쓰기가 몰린다. Sorted Set 은 항상 정렬된 상태를 유지하므로
조회 시 정렬 비용이 없다.

## 진행 상황

- [x] 1. 기획 · 설계
- [x] 2. 프로젝트 생성 (Gradle · 의존성 · 기본 구조)
- [x] 3. 회원 / 인증 (JWT) → 리뷰 CRUD
- [x] 4-1. TMDB 연동 + 검색 · 페이징
- [x] 4-2. Redis 캐싱 + 인기 영화
- [x] 5-1. 프로파일 분리 + MySQL 설정
- [x] 5-2. Dockerfile (멀티 스테이지)
- [x] 5-3. Docker Compose (app + mysql + redis)
- [x] 5-4. GitHub Actions CI
- [x] 5-5. 배포 파이프라인 작성 (CD 워크플로 · EC2 가이드)
- [x] 5-6. 실제 EC2 인스턴스에 배포
