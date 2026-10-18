package com.clouddesk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
class CloudDeskApplicationTests {

	@Autowired
	private Flyway flyway;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	@Transactional
	void requiresPasswordHashesAfterAuthenticationMigration() {
		assertEquals("10", flyway.info().current().getVersion().getVersion());

		assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
				"INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)",
				"Invalid User",
				"invalid@example.com",
				null));
	}

	@Test
	void preservesAndDisablesLegacyUsersDuringMigration() {
		String databaseUrl = "jdbc:h2:mem:legacy-user-migration;DB_CLOSE_DELAY=-1";
		Flyway versionTwo = Flyway.configure()
				.dataSource(databaseUrl, "sa", "")
				.locations("classpath:db/migration")
				.target(MigrationVersion.fromVersion("2"))
				.load();
		versionTwo.migrate();

		JdbcTemplate legacyDatabase = new JdbcTemplate(
				new DriverManagerDataSource(databaseUrl, "sa", ""));
		legacyDatabase.update(
				"INSERT INTO users (name, email) VALUES (?, ?)",
				"Legacy User",
				"legacy@example.com");

		Flyway.configure()
				.dataSource(databaseUrl, "sa", "")
				.locations("classpath:db/migration")
				.load()
				.migrate();

		assertEquals("{disabled}", legacyDatabase.queryForObject(
				"SELECT password_hash FROM users WHERE email = ?",
				String.class,
				"legacy@example.com"));
		assertFalse(legacyDatabase.queryForObject(
				"SELECT enabled FROM users WHERE email = ?",
				Boolean.class,
				"legacy@example.com"));
	}

}
