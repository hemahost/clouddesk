package com.clouddesk;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class CloudDeskApplicationTests {

	@Autowired
	private Flyway flyway;

	@Test
	void contextLoads() {
		assertEquals("1", flyway.info().current().getVersion().getVersion());
	}

}
