package dev.naporta.api;

import dev.naporta.order.OrderStatus;
import dev.naporta.order.ReturnReason;
import jakarta.validation.constraints.NotNull;

@ReasonMatchesResult
record ResultRequest(@NotNull Result result, ReturnReason reason) {

	enum Result {

		ENTREGUE(OrderStatus.ENTREGUE), DEVOLVIDO(OrderStatus.DEVOLVIDO);

		final OrderStatus status;

		Result(OrderStatus status) {
			this.status = status;
		}

	}

}
