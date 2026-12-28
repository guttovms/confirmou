package dev.podeenviar.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressCorrection(
		@NotBlank @Size(max = 120) @PlainText String street,
		@NotBlank @Size(max = 20) @PlainText String streetNumber,
		@Size(max = 80) @PlainText String complement,
		@NotBlank @Size(max = 80) @PlainText String district,
		@NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}") String postalCode) {

}
