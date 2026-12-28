package dev.podeenviar.demo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Primary
@Component
@Profile("demo")
class DemoClock extends Clock {

	private static final Clock PRESENT = Clock.tickMillis(ZoneOffset.UTC);

	private volatile Clock current = PRESENT;

	void holdAt(Instant at) {
		current = Clock.fixed(at, ZoneOffset.UTC);
	}

	void release() {
		current = PRESENT;
	}

	synchronized void advance(Duration duration) {
		current = Clock.offset(current, duration);
	}

	@Override
	public Instant instant() {
		return current.instant();
	}

	@Override
	public ZoneId getZone() {
		return current.getZone();
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return current.withZone(zone);
	}

}
