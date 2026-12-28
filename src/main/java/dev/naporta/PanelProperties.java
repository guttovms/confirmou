package dev.naporta;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties("naporta.panel")
record PanelProperties(@NotBlank String username, @NotBlank @Size(min = 12, max = 72) String password) {

}
