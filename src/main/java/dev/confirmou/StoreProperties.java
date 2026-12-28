package dev.confirmou;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Validated
@ConfigurationProperties("confirmou.store")
public record StoreProperties(@NotBlank String name,
		@NotBlank @Pattern(regexp = "https?://.*[^/]") String publicUrl) {

}
