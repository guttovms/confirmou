package dev.naporta;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class NaportaApplicationTests extends IntegrationTest {

	@Autowired
	private Clock clock;

	@Test
	void startsWithADatabaseAndAClock() {
		assertThat(clock.instant()).isBeforeOrEqualTo(Instant.now());
	}

}
