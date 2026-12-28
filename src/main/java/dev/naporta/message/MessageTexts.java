package dev.naporta.message;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

import org.springframework.stereotype.Component;

import dev.naporta.StoreProperties;
import dev.naporta.order.OrderContact;

@Component
class MessageTexts {

	private static final Locale BRAZIL = Locale.of("pt", "BR");

	private final StoreProperties store;

	MessageTexts(StoreProperties store) {
		this.store = store;
	}

	String confirmation(OrderContact order) {
		return "Olá, %s! Aqui é a %s. Recebemos o pedido %s, de %s, para pagar na entrega. Confirme, corrija o endereço ou cancele: %s"
			.formatted(order.customerName(), store.name(), order.number(), money(order.totalCents()), link(order));
	}

	String reminder(OrderContact order) {
		return "%s, o pedido %s da %s ainda espera sua resposta. Ele só é enviado depois de confirmado: %s"
			.formatted(order.customerName(), order.number(), store.name(), link(order));
	}

	private String link(OrderContact order) {
		return store.publicUrl() + "/c/" + order.token();
	}

	private static String money(long cents) {
		return NumberFormat.getCurrencyInstance(BRAZIL).format(BigDecimal.valueOf(cents, 2)).replace('\u00a0', ' ');
	}

}
