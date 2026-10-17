package com.clouddesk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
class CloudDeskApplicationTests {

	@Autowired
	private Flyway flyway;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	@Transactional
	void appliesPasswordStorageMigrationWithoutBreakingLegacyUsers() {
		assertEquals("2", flyway.info().current().getVersion().getVersion());

		jdbcTemplate.update(
				"INSERT INTO users (name, email) VALUES (?, ?)",
				"Legacy User",
				"legacy@example.com");

		String passwordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM users WHERE email = ?",
				String.class,
				"legacy@example.com");
		assertNull(passwordHash);
	}

}
