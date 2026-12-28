package dev.naporta.api;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;

@Validated
@ConfigurationProperties("naporta")
public record NaportaProperties(String apiKey) {

	@AssertTrue(message = "naporta.api-key precisa ter pelo menos 32 caracteres")
	public boolean isApiKeyAccepted() {
		return apiKey.length() >= 32 && !apiKey.isBlank();
	}

}
