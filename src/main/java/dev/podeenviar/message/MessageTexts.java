package dev.podeenviar.message;

import org.springframework.stereotype.Component;

import dev.podeenviar.Formats;
import dev.podeenviar.StoreProperties;
import dev.podeenviar.order.OrderContact;

@Component
class MessageTexts {

	private final StoreProperties store;

	private final Formats format;

	MessageTexts(StoreProperties store, Formats format) {
		this.store = store;
		this.format = format;
	}

	String confirmation(OrderContact order) {
		return "Olá, %s! Aqui é a %s. Recebemos o pedido %s, de %s, para pagar na entrega. Confirme, corrija o endereço ou cancele: %s"
			.formatted(order.customerName(), store.name(), order.number(), format.money(order.totalCents()), link(order));
	}

	String reminder(OrderContact order) {
		return "%s, o pedido %s da %s ainda espera sua resposta. Ele só é enviado depois de confirmado: %s"
			.formatted(order.customerName(), order.number(), store.name(), link(order));
	}

	private String link(OrderContact order) {
		return store.publicUrl() + "/c/" + order.token();
	}

}
