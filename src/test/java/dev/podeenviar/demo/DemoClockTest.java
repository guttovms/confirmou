package dev.podeenviar.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class DemoClockTest {

	private final DemoClock clock = new DemoClock();

	@Test
	void standsStillInThePastAndComesBackToThePresent() {
		var past = Instant.parse("2026-01-01T12:00:00Z");

		clock.holdAt(past);
		assertThat(clock.instant()).isEqualTo(past);

		clock.release();
		assertThat(Duration.between(clock.instant(), Instant.now()).abs()).isLessThan(Duration.ofMinutes(1));
	}

	@Test
	void keepsRunningAfterEachAdvance() {
		clock.advance(Duration.ofHours(4));
		clock.advance(Duration.ofHours(24));

		var ahead = Duration.between(Instant.now(), clock.instant());
		assertThat(ahead).isBetween(Duration.ofHours(28).minusMinutes(1), Duration.ofHours(28).plusMinutes(1));
	}

}
