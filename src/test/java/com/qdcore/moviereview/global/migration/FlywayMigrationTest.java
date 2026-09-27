package com.qdcore.moviereview.global.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 마이그레이션 SQL 이 실제 MySQL 에서 동작하고, 그 결과가 엔티티 매핑과 일치하는지 검증한다.
 *
 * 개발·테스트는 H2 를 쓰기 때문에 MySQL 전용 문법(ENUM, ENGINE=InnoDB)이 들어간
 * 마이그레이션은 평소 테스트로 검증되지 않는다. 이 테스트만 실제 MySQL 을 요구하므로
 * 태그로 분리해 두고 CI 의 MySQL 서비스 컨테이너와 함께 실행한다.
 *
 * <pre>
 *   ./gradlew test            → 이 테스트 제외 (Docker/MySQL 불필요)
 *   ./gradlew migrationTest   → 이 테스트만 실행 (MySQL 필요)
 * </pre>
 *
 * 컨텍스트가 뜨는 것 자체가 이미 검증이다.
 * Flyway 가 V1 을 적용하고, Hibernate 가 ddl-auto=validate 로 스키마를 대조한다.
 * 엔티티에 컬럼을 추가하고 마이그레이션을 빠뜨리면 여기서 기동이 실패한다.
 */
@Tag("migration")
@SpringBootTest
@ActiveProfiles("migration")
@DisplayName("Flyway 마이그레이션 검증 (실제 MySQL)")
class FlywayMigrationTest {

	@Autowired
	private Flyway flyway;

	@Autowired
	private DataSource dataSource;

	@Test
	@DisplayName("마이그레이션이 하나도 빠짐없이 적용된다")
	void allMigrationsApplied() {
		MigrationInfo[] applied = flyway.info().applied();

		assertThat(applied).isNotEmpty();
		assertThat(flyway.info().pending())
				.as("적용되지 않고 남은 마이그레이션이 없어야 한다")
				.isEmpty();

		assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
	}

	@Test
	@DisplayName("엔티티가 기대하는 테이블이 모두 생성된다")
	void expectedTablesExist() throws Exception {
		assertThat(tableNames()).contains("member", "movie", "review");
	}

	@Test
	@DisplayName("동시성 방어용 유니크 제약이 실제로 걸려 있다")
	void uniqueConstraintsExist() throws Exception {
		assertThat(uniqueIndexNames("member")).contains("uk_member_email");
		assertThat(uniqueIndexNames("movie")).contains("uk_movie_tmdb_id");
		assertThat(uniqueIndexNames("review")).contains("uk_review_movie_member");
	}

	@Test
	@DisplayName("리뷰의 외래키가 영화와 회원을 참조한다")
	void foreignKeysExist() throws Exception {
		try (Connection connection = dataSource.getConnection()) {
			DatabaseMetaData meta = connection.getMetaData();
			List<String> referenced = new ArrayList<>();

			try (ResultSet rs = meta.getImportedKeys(connection.getCatalog(), null, "review")) {
				while (rs.next()) {
					referenced.add(rs.getString("PKTABLE_NAME").toLowerCase());
				}
			}

			assertThat(referenced).contains("movie", "member");
		}
	}

	private List<String> tableNames() throws Exception {
		try (Connection connection = dataSource.getConnection()) {
			DatabaseMetaData meta = connection.getMetaData();
			List<String> names = new ArrayList<>();

			try (ResultSet rs = meta.getTables(connection.getCatalog(), null, "%", new String[] {"TABLE"})) {
				while (rs.next()) {
					names.add(rs.getString("TABLE_NAME").toLowerCase());
				}
			}
			return names;
		}
	}

	private List<String> uniqueIndexNames(String table) throws Exception {
		try (Connection connection = dataSource.getConnection()) {
			DatabaseMetaData meta = connection.getMetaData();
			List<String> names = new ArrayList<>();

			try (ResultSet rs = meta.getIndexInfo(connection.getCatalog(), null, table, true, false)) {
				while (rs.next()) {
					String name = rs.getString("INDEX_NAME");
					if (name != null) {
						names.add(name.toLowerCase());
					}
				}
			}
			return names;
		}
	}
}
