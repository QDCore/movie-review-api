# 🎬 MovieReview API

영화 리뷰 커뮤니티 백엔드 REST API.
회원이 TMDB 기반 영화 정보를 검색하고, 영화별로 리뷰·평점을 남긴다.

> 신입 백엔드 포트폴리오 프로젝트. 기획 문서는 [PROJECT_OVERVIEW.md](PROJECT_OVERVIEW.md) 참고.

## 기술 스택

| 영역 | 기술 |
|------|------|
| 언어 | Java 21 |
| 프레임워크 | Spring Boot 3.5.16 |
| DB 접근 | Spring Data JPA (Hibernate) |
| DB | MySQL (로컬 개발 초기: H2) |
| 캐시 | Redis |
| 인증 | Spring Security + JWT |
| 외부 API | TMDB (The Movie Database) |
| 빌드 | Gradle 8.14.3 |
| 인프라 | Docker Compose, GitHub Actions |

## 실행 방법

```bash
./gradlew bootRun
```

기본 포트는 `8080`, DB는 메모리 H2로 뜬다.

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

현재 **58개 테스트 / 라인 커버리지 94%, 분기 커버리지 100%** (DTO·설정 클래스 제외).

## 패키지 구조

```
com.qdcore.moviereview
├── member/     회원 (엔티티 · 가입 · 조회)
├── auth/       인증 (로그인 · 토큰 발급)
├── movie/      영화 (TMDB 연동 · Redis 캐싱 예정)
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
| 리뷰 작성 | POST | `/api/movies/{movieId}/reviews` | ✅ | ✅ |
| 리뷰 목록 | GET | `/api/movies/{movieId}/reviews` | ❌ | ✅ |
| 리뷰 수정 | PUT | `/api/reviews/{reviewId}` | ✅ 본인 | ✅ |
| 리뷰 삭제 | DELETE | `/api/reviews/{reviewId}` | ✅ 본인 | ✅ |
| 영화 검색 | GET | `/api/movies?query=&page=` | ❌ | 4단계 |
| 영화 상세 | GET | `/api/movies/{movieId}` | ❌ | 4단계 |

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
| `V001` | 404 | 영화 없음 |
| `R001` | 404 | 리뷰 없음 |
| `R002` | 409 | 같은 영화에 리뷰 중복 |
| `R003` | 403 | 본인 리뷰 아님 |
| `A001` | 401 | 로그인 실패 |
| `A002` / `A003` | 401 | 토큰 무효 / 만료 |
| `A004` | 401 | 인증 필요 |

## 진행 상황

- [x] 1. 기획 · 설계
- [x] 2. 프로젝트 생성 (Gradle · 의존성 · 기본 구조)
- [x] 3. 회원 / 인증 (JWT) → 리뷰 CRUD
- [ ] 4. TMDB 연동 + Redis 캐싱 + 검색 · 페이징
- [ ] 5. Docker Compose → CI → 배포
