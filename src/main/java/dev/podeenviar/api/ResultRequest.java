package dev.podeenviar.api;

import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.ReturnReason;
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
