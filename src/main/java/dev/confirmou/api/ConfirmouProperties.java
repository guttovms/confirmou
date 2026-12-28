package dev.confirmou.api;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;

@Validated
@ConfigurationProperties("confirmou")
public record ConfirmouProperties(String apiKey) {

	@AssertTrue(message = "confirmou.api-key precisa ter pelo menos 32 caracteres")
	public boolean isApiKeyAccepted() {
		return apiKey.length() >= 32 && !apiKey.isBlank();
	}

}
