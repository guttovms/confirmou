package dev.podeenviar.order;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Embeddable
public record Address(
		@NotBlank @Size(max = 120) @PlainText String street,
		@NotBlank @Size(max = 20) @PlainText String streetNumber,
		@Size(max = 80) @PlainText String complement,
		@NotBlank @Size(max = 80) @PlainText String district,
		@NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}") String postalCode,
		@NotBlank @Size(max = 80) @PlainText String city,
		@NotBlank @Pattern(regexp = "[A-Z]{2}") String state) {

	Address corrected(AddressCorrection correction) {
		return new Address(correction.street(), correction.streetNumber(), correction.complement(),
				correction.district(), correction.postalCode(), city, state);
	}

}
