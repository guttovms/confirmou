package dev.naporta.order;

import static dev.naporta.order.Actor.CLIENTE;
import static dev.naporta.order.Actor.LOJA;
import static dev.naporta.order.Actor.RELOGIO;
import static dev.naporta.order.OrderStatus.AGUARDANDO;
import static dev.naporta.order.OrderStatus.CANCELADO;
import static dev.naporta.order.OrderStatus.CONFIRMADO;
import static dev.naporta.order.OrderStatus.DEVOLVIDO;
import static dev.naporta.order.OrderStatus.ENTREGUE;
import static dev.naporta.order.OrderStatus.LIBERADO;
import static dev.naporta.order.OrderStatus.SEM_RESPOSTA;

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
