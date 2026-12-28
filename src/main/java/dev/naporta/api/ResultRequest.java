package dev.naporta.api;

import dev.naporta.order.OrderStatus;
import dev.naporta.order.ReturnReason;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

record ResultRequest(@NotNull Result result, ReturnReason reason) {

	enum Result {

		ENTREGUE(OrderStatus.ENTREGUE), DEVOLVIDO(OrderStatus.DEVOLVIDO);

		final OrderStatus status;

		Result(OrderStatus status) {
			this.status = status;
		}

	}

	@AssertTrue(message = "informe o motivo apenas quando o pedido foi devolvido")
	public boolean isReasonConsistent() {
		return result == null || (result == Result.DEVOLVIDO) == (reason != null);
	}

}
