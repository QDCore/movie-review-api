-- 최초 스키마.
-- Hibernate 가 ddl-auto 로 만들던 구조를 그대로 옮기되, 제약 조건에 읽을 수 있는 이름을 붙였다.
-- Hibernate 가 자동 생성한 이름(UKmbmcqelty0fbrvxp1q58dn57t)은 오류 로그에서 원인을 알 수 없다.

CREATE TABLE member
(
    id         BIGINT               NOT NULL AUTO_INCREMENT,
    email      VARCHAR(100)         NOT NULL,
    password   VARCHAR(255)         NOT NULL,
    nickname   VARCHAR(30)          NOT NULL,
    -- @Enumerated(STRING) 은 MySQL 에서 ENUM 으로 매핑된다. 순서는 enum 상수 순서를 따른다.
    role       ENUM ('ADMIN','USER') NOT NULL,
    created_at DATETIME(6)          NOT NULL,
    updated_at DATETIME(6)          NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_email UNIQUE (email)
) ENGINE = InnoDB;

CREATE TABLE movie
(
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    tmdb_id        BIGINT       NOT NULL,
    title          VARCHAR(300) NOT NULL,
    original_title VARCHAR(300) NULL,
    overview       VARCHAR(2000) NULL,
    poster_path    VARCHAR(300) NULL,
    release_date   DATE         NULL,
    runtime        INT          NULL,
    -- 기본형 double 필드이므로 NOT NULL 이어야 한다. NULL 이 들어오면 매핑 시점에 예외가 난다.
    vote_average   DOUBLE       NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    -- 같은 영화를 두 번 저장하지 않기 위한 제약. 동시 요청 시 중복 삽입을 막는 최후의 방어선이다.
    CONSTRAINT uk_movie_tmdb_id UNIQUE (tmdb_id)
) ENGINE = InnoDB;

CREATE TABLE review
(
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    movie_id   BIGINT        NOT NULL,
    member_id  BIGINT        NOT NULL,
    rating     INT           NOT NULL,
    content    VARCHAR(1000) NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    updated_at DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    -- 한 회원은 한 영화에 리뷰를 하나만 남길 수 있다.
    CONSTRAINT uk_review_movie_member UNIQUE (movie_id, member_id),
    CONSTRAINT fk_review_movie FOREIGN KEY (movie_id) REFERENCES movie (id),
    CONSTRAINT fk_review_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE = InnoDB;

-- 영화별 리뷰 목록은 최신순 정렬로 조회한다. (movie_id, created_at) 복합 인덱스로 정렬 비용을 줄인다.
CREATE INDEX idx_review_movie_created_at ON review (movie_id, created_at DESC);
