# 🎬 MovieReview — 영화 리뷰 커뮤니티 (백엔드)

> 신입 백엔드 취업 포트폴리오 **2번째 프로젝트**.
> 1번째(BookLog)에서 증명한 기본기(REST/JPA/JWT 인증/예외처리) 위에, **실무형 백엔드 심화 기술**을 얹는 것이 목표.

---

## 개요
회원이 영화 정보를 검색하고, 영화별로 리뷰·평점을 남기는 커뮤니티 백엔드 API 서버.
영화 데이터는 외부 API(TMDB)에서 가져와 캐싱한다.

## 이 프로젝트로 새로 증명할 것 (BookLog엔 없던 것)
- **외부 API 연동** (TMDB 영화 정보 가져오기)
- **Redis 캐싱** (반복 조회되는 영화 데이터/인기 목록)
- **검색 + 페이징** (제목 검색, 목록 페이지네이션)
- **MySQL** (H2 → 실제 운영 DB)
- **Docker Compose** (app + MySQL + Redis 한 번에 실행)
- **CI/CD + AWS 배포** (GitHub Actions → 빌드 → 배포)

## 기술 스택
| 영역 | 기술 |
|------|------|
| 언어 | Java 21 |
| 프레임워크 | Spring Boot 3.x |
| DB 접근 | Spring Data JPA |
| DB | MySQL (개발 초기 H2 가능) |
| 캐시 | Redis |
| 인증 | Spring Security + JWT (BookLog 방식 재사용) |
| 외부 API | TMDB (The Movie Database) |
| 빌드/인프라 | Gradle, Docker Compose, GitHub Actions, AWS |

## MVP 기능
- [ ] 회원가입 / 로그인 (JWT) — BookLog 패턴 재사용
- [ ] 영화 검색 (TMDB 연동) + 페이징
- [ ] 영화 상세 조회 (+ Redis 캐싱)
- [ ] 영화별 리뷰·평점 CRUD (본인 것만 수정·삭제)
- [ ] 예외 처리 / 입력값 검증
- [ ] 인기 영화 목록 (조회수/평점 기반, Redis 활용)

## 확장 기능 (MVP 후 선택)
- [ ] Docker Compose 로 로컬 통합 실행
- [ ] GitHub Actions CI (빌드·테스트 자동화)
- [ ] AWS 배포
- [ ] 좋아요, 리뷰 정렬/필터

## DB 설계 (초안, MVP 기준)
- **MEMBER** (id, email, password, nickname, created_at)
- **MOVIE** (id, tmdb_id, title, overview, poster_path, ... — TMDB에서 받아 저장/캐시)
- **REVIEW** (id, movie_id[FK], member_id[FK], rating, content, created_at, updated_at)

관계: MEMBER 1—N REVIEW, MOVIE 1—N REVIEW

## API 명세 (초안)
| 기능 | Method | URL | 인증 |
|------|--------|-----|------|
| 회원가입 | POST | `/api/members/signup` | ❌ |
| 로그인 | POST | `/api/members/login` | ❌ |
| 영화 검색 | GET | `/api/movies?query=&page=` | ❌ |
| 영화 상세 | GET | `/api/movies/{id}` | ❌ |
| 리뷰 작성 | POST | `/api/movies/{movieId}/reviews` | ✅ |
| 리뷰 목록 | GET | `/api/movies/{movieId}/reviews` | ❌ |
| 리뷰 수정 | PUT | `/api/reviews/{id}` | ✅(본인) |
| 리뷰 삭제 | DELETE | `/api/reviews/{id}` | ✅(본인) |

## BookLog에서 그대로 가져올 수 있는 자산
- JWT 인증 구조(JwtProvider/Filter/EntryPoint/SecurityConfig)
- 예외 처리(@RestControllerAdvice + 커스텀 예외 → 상태코드 매핑)
- 응답 DTO 패턴(record + from(), 비밀번호 등 민감정보 제외)
- 계층 구조(Controller→Service→Repository→Entity)

## 진행 단계
1. 기획·설계 (이 문서)
2. 프로젝트 생성 (start.spring.io, MySQL/Redis/Web/JPA/Security/Validation 의존성)
3. 회원/인증 (BookLog 재사용) → 리뷰 CRUD
4. TMDB 연동 + Redis 캐싱 + 검색/페이징
5. Docker Compose → CI → 배포

## 작업 방식 (사용자 요청)
- 개념을 먼저 쉽게 설명한 뒤 코드를 보여줄 것
- 코드는 작은 단위로 나눠 한 줄씩 왜 그런지 설명
- 모르는 용어는 넘어가지 말고 짚어줄 것
- 각 기능 단계가 끝날 때마다 묻지 말고 자동으로 git commit & push, 결과만 보고
- GitHub 계정: QDCore (BookLog와 동일 계정)

---

## 🚀 새 섹션 킥오프 프롬프트 (아래를 새 세션에 붙여넣기)

> 안녕. 나는 신입 백엔드 취업을 준비 중이고, 첫 프로젝트(BookLog: Spring Boot 독서기록 API)를 완성한 상태다.
> 이제 2번째 포트폴리오 **MovieReview(영화 리뷰 커뮤니티)** 를 시작한다.
> 목표는 BookLog에 없던 **외부 API 연동, Redis 캐싱, 검색·페이징, MySQL, Docker, CI/CD 배포**를 배우는 것이다.
> 같은 폴더의 `PROJECT_OVERVIEW.md`에 기획(기능·DB·API·기술스택)이 정리돼 있다.
> 나는 초보이니 개념을 먼저 쉽게 설명하고, 코드는 작은 단위로 한 줄씩 왜 그런지 설명하며 진행해달라.
> 각 단계가 끝나면 자동으로 커밋·푸시하고 결과만 보고해달라. GitHub 계정은 QDCore다.
> 먼저 `PROJECT_OVERVIEW.md`를 읽고, **2단계(프로젝트 생성)** 부터 시작하자.
