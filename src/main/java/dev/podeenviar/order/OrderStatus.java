package dev.podeenviar.order;

public enum OrderStatus {

	AGUARDANDO, SEM_RESPOSTA, CONFIRMADO, LIBERADO, ENTREGUE, DEVOLVIDO, CANCELADO;

	public boolean changedSince(OrderStatus seen) {
		return this != seen && !(this == SEM_RESPOSTA && seen == AGUARDANDO);
	}

	public boolean isClosed() {
		return Transitions.closed(this);
	}

}
