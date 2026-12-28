package dev.podeenviar.deadline;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class DeadlinePropertiesTest {

	private final ApplicationContextRunner app = new ApplicationContextRunner().withUserConfiguration(Settings.class)
		.withPropertyValues("podeenviar.deadlines.expire-after=24h");

	@Test
	void startsWhenTheReminderComesFirst() {
		app.withPropertyValues("podeenviar.deadlines.reminder-after=4h")
			.run(context -> assertThat(context).hasNotFailed());
	}

	@Test
	void refusesToStartWhenTheReminderIsNotBeforeTheDeadline() {
		app.withPropertyValues("podeenviar.deadlines.reminder-after=24h")
			.run(context -> assertThat(context).getFailure()
				.rootCause()
				.hasMessageContaining("o lembrete deve vir antes do fim do prazo"));
	}

	@EnableConfigurationProperties(DeadlineProperties.class)
	static class Settings {

	}

}
