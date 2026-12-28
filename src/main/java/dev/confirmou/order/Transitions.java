package dev.confirmou.order;

import static dev.confirmou.order.Actor.CLIENTE;
import static dev.confirmou.order.Actor.LOJA;
import static dev.confirmou.order.Actor.RELOGIO;
import static dev.confirmou.order.OrderStatus.AGUARDANDO;
import static dev.confirmou.order.OrderStatus.CANCELADO;
import static dev.confirmou.order.OrderStatus.CONFIRMADO;
import static dev.confirmou.order.OrderStatus.DEVOLVIDO;
import static dev.confirmou.order.OrderStatus.ENTREGUE;
import static dev.confirmou.order.OrderStatus.LIBERADO;
import static dev.confirmou.order.OrderStatus.SEM_RESPOSTA;

import java.util.Map;
import java.util.Set;

public final class Transitions {

	private static final Map<OrderStatus, Map<OrderStatus, Set<Actor>>> ALLOWED = Map.of(
			AGUARDANDO, Map.of(
					CONFIRMADO, Set.of(CLIENTE, LOJA),
					CANCELADO, Set.of(CLIENTE, LOJA),
					SEM_RESPOSTA, Set.of(RELOGIO)),
			SEM_RESPOSTA, Map.of(
					CONFIRMADO, Set.of(CLIENTE, LOJA),
					CANCELADO, Set.of(CLIENTE, LOJA)),
			CONFIRMADO, Map.of(
					CANCELADO, Set.of(CLIENTE, LOJA),
					LIBERADO, Set.of(LOJA)),
			LIBERADO, Map.of(
					ENTREGUE, Set.of(LOJA),
					DEVOLVIDO, Set.of(LOJA)));

	private static final Set<OrderStatus> ADDRESS_OPEN = Set.of(AGUARDANDO, SEM_RESPOSTA, CONFIRMADO);

	private Transitions() {
	}

	public static boolean allowed(OrderStatus from, OrderStatus to, Actor actor) {
		return ALLOWED.getOrDefault(from, Map.of()).getOrDefault(to, Set.of()).contains(actor);
	}

	static boolean closed(OrderStatus status) {
		return !ALLOWED.containsKey(status);
	}

	static boolean acceptsAddressCorrection(OrderStatus status) {
		return ADDRESS_OPEN.contains(status);
	}

}
