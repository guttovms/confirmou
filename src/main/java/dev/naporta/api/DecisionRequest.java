package dev.naporta.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record DecisionRequest(@NotNull Decision decision, @NotBlank @Size(max = 200) String reason) {

	enum Decision {

		CONFIRMAR, CANCELAR

	}

}
