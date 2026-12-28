package dev.podeenviar.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

class TransitionsTest {

	private static final Set<String> EXPECTED = Set.of(
			"AGUARDANDO > CONFIRMADO por CLIENTE",
			"AGUARDANDO > CONFIRMADO por LOJA",
			"AGUARDANDO > CANCELADO por CLIENTE",
			"AGUARDANDO > CANCELADO por LOJA",
			"AGUARDANDO > SEM_RESPOSTA por RELOGIO",
			"SEM_RESPOSTA > CONFIRMADO por CLIENTE",
			"SEM_RESPOSTA > CONFIRMADO por LOJA",
			"SEM_RESPOSTA > CANCELADO por CLIENTE",
			"SEM_RESPOSTA > CANCELADO por LOJA",
			"CONFIRMADO > CANCELADO por CLIENTE",
			"CONFIRMADO > CANCELADO por LOJA",
			"CONFIRMADO > LIBERADO por LOJA",
			"LIBERADO > ENTREGUE por LOJA",
			"LIBERADO > DEVOLVIDO por LOJA");

	@Test
	void allowsExactlyTheChangesInTheDesign() {
		var allowed = new TreeSet<String>();
		for (var from : OrderStatus.values()) {
			for (var to : OrderStatus.values()) {
				for (var actor : Actor.values()) {
					if (Transitions.allowed(from, to, actor)) {
						allowed.add(from + " > " + to + " por " + actor);
					}
				}
			}
		}
		assertThat(allowed).containsExactlyInAnyOrderElementsOf(EXPECTED);
	}

	@Test
	void acceptsAddressCorrectionOnlyBeforeRelease() {
		var accepting = new TreeSet<OrderStatus>();
		for (var status : OrderStatus.values()) {
			if (Transitions.acceptsAddressCorrection(status)) {
				accepting.add(status);
			}
		}
		assertThat(accepting).containsExactlyInAnyOrder(OrderStatus.AGUARDANDO, OrderStatus.SEM_RESPOSTA,
				OrderStatus.CONFIRMADO);
	}

}
