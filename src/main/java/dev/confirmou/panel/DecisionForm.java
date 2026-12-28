package dev.confirmou.panel;

import dev.confirmou.order.OrderStatus;
import dev.confirmou.order.PlainText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record DecisionForm(@NotNull Decision decision, @NotBlank @Size(max = 200) @PlainText String reason,
		@NotNull OrderStatus seen) {

	DecisionForm {
		reason = reason == null ? null : reason.strip().replaceAll("\\s+", " ");
	}

	enum Decision {

		CONFIRMAR, CANCELAR

	}

}
