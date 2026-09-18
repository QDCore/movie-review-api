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

## 패키지 구조

```
com.qdcore.moviereview
├── member/     회원 · 인증
├── movie/      영화 (TMDB 연동 · Redis 캐싱)
├── review/     리뷰 · 평점
└── global/     공통 (설정, 예외 처리, 응답 포맷)
```

## API 명세

| 기능 | Method | URL | 인증 |
|------|--------|-----|------|
| 회원가입 | POST | `/api/members/signup` | ❌ |
| 로그인 | POST | `/api/members/login` | ❌ |
| 영화 검색 | GET | `/api/movies?query=&page=` | ❌ |
| 영화 상세 | GET | `/api/movies/{id}` | ❌ |
| 리뷰 작성 | POST | `/api/movies/{movieId}/reviews` | ✅ |
| 리뷰 목록 | GET | `/api/movies/{movieId}/reviews` | ❌ |
| 리뷰 수정 | PUT | `/api/reviews/{id}` | ✅ 본인 |
| 리뷰 삭제 | DELETE | `/api/reviews/{id}` | ✅ 본인 |

## 진행 상황

- [x] 1. 기획 · 설계
- [x] 2. 프로젝트 생성 (Gradle · 의존성 · 기본 구조)
- [ ] 3. 회원 / 인증 (JWT) → 리뷰 CRUD
- [ ] 4. TMDB 연동 + Redis 캐싱 + 검색 · 페이징
- [ ] 5. Docker Compose → CI → 배포
