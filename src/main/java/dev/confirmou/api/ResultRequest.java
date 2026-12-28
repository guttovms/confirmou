package dev.confirmou.api;

import dev.confirmou.order.OrderStatus;
import dev.confirmou.order.ReturnReason;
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
