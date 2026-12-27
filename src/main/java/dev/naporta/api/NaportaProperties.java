package dev.naporta.api;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties("naporta")
public record NaportaProperties(@NotBlank @Size(min = 32) String apiKey) {

}
