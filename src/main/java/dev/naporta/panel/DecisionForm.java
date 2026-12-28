package dev.naporta.panel;

import dev.naporta.order.PlainText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record DecisionForm(@NotNull Decision decision, @NotBlank @Size(max = 200) @PlainText String reason) {

	enum Decision {

		CONFIRMAR, CANCELAR

	}

}
