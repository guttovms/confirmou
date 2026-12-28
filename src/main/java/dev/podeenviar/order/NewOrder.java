package dev.podeenviar.order;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record NewOrder(
		@NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{0,63}") String number,
		@NotBlank @Size(max = 60) @PlainText String customerName,
		@NotBlank @Pattern(regexp = "\\+?\\d{10,15}") String customerPhone,
		@NotEmpty @Size(max = 100) List<@NotNull @Valid OrderItem> items,
		@NotNull @Positive Long totalCents,
		@NotNull @PositiveOrZero Long freightOutCents,
		@NotNull @PositiveOrZero Long freightReturnCents,
		@NotNull @Valid Address address) {

}
