package dev.naporta;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties("naporta.panel")
record PanelProperties(@NotBlank @Pattern(regexp = "[ -~]*", message = PanelProperties.NO_ACCENTS) String username,
		@NotBlank @Size(min = 12, max = 72) @Pattern(regexp = "[ -~]*", message = PanelProperties.NO_ACCENTS) String password) {

	static final String NO_ACCENTS = "use só letras sem acento, números e símbolos comuns";

}
