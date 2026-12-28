package dev.podeenviar;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Validated
@ConfigurationProperties("podeenviar.panel")
record PanelProperties(
		@NotBlank @Pattern(regexp = "[ -~]*", message = "use só letras sem acento, números e símbolos comuns") String username,
		String password) {

	@AssertTrue(message = "podeenviar.panel.password precisa ter de 12 a 72 caracteres, sem acento")
	public boolean isPasswordAccepted() {
		return password.matches("[ -~]{12,72}") && !password.isBlank();
	}

}
