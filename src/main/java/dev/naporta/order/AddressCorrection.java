package dev.naporta.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressCorrection(
		@NotBlank @Size(max = 120) String street,
		@NotBlank @Size(max = 20) String streetNumber,
		@Size(max = 80) String complement,
		@NotBlank @Size(max = 80) String district,
		@NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}") String postalCode) {

}
