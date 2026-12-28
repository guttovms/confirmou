package dev.podeenviar.message;

import java.time.Duration;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("podeenviar.messages")
record MessageProperties(@Min(1) @Max(10) int maxAttempts, @NotNull @DurationMin(seconds = 1) Duration retryDelay) {

	Duration delayAfter(int attempt) {
		return retryDelay.multipliedBy(1L << (attempt - 1));
	}

}
