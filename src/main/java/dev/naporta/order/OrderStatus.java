package dev.naporta.order;

public enum OrderStatus {

	AGUARDANDO, SEM_RESPOSTA, CONFIRMADO, LIBERADO, ENTREGUE, DEVOLVIDO, CANCELADO;

	public boolean isClosed() {
		return Transitions.closed(this);
	}

}
