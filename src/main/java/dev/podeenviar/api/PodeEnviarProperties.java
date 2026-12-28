package dev.podeenviar.api;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;

@Validated
@ConfigurationProperties("podeenviar")
public record PodeEnviarProperties(String apiKey) {

	@AssertTrue(message = "podeenviar.api-key precisa ter pelo menos 32 caracteres")
	public boolean isApiKeyAccepted() {
		return apiKey.length() >= 32 && !apiKey.isBlank();
	}

}
