package dev.confirmou.deadline;

import java.time.Duration;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("confirmou.deadlines")
record DeadlineProperties(@NotNull @DurationMin(seconds = 1) Duration reminderAfter, @NotNull Duration expireAfter) {

	@AssertTrue(message = "o lembrete deve vir antes do fim do prazo")
	public boolean isReminderBeforeExpiry() {
		return reminderAfter == null || expireAfter == null || reminderAfter.compareTo(expireAfter) < 0;
	}

}
