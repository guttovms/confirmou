package dev.podeenviar.api;

import dev.podeenviar.order.PlainText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record DecisionRequest(@NotNull Decision decision, @NotBlank @Size(max = 200) @PlainText String reason) {

	enum Decision {

		CONFIRMAR, CANCELAR

	}

}
