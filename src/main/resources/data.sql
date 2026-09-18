-- 로컬 개발용 시드 데이터.
-- spring.sql.init.mode 기본값이 embedded 라서 H2 에서만 실행되고 MySQL 에서는 무시된다.
-- 4단계에서 TMDB 연동이 붙으면 이 파일은 제거한다.

INSERT INTO movie (tmdb_id, title, overview, poster_path, release_date, created_at, updated_at) VALUES
(603, '매트릭스', '평범한 회사원 네오는 자신이 살던 세계가 가상현실임을 알게 된다.', '/matrix.jpg', '1999-05-15', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(27205, '인셉션', '타인의 꿈에 침투해 생각을 훔치는 특수 보안요원 코브의 이야기.', '/inception.jpg', '2010-07-21', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(157336, '인터스텔라', '황폐해진 지구를 떠나 새로운 행성을 찾아 떠나는 탐사대의 여정.', '/interstellar.jpg', '2014-11-06', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
