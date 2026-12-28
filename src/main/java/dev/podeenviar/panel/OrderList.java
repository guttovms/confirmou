package dev.podeenviar.panel;

import java.util.Arrays;
import java.util.Set;

import dev.podeenviar.order.OrderStatus;

enum OrderList {

	UNANSWERED("sem-resposta", "Sem resposta", "circle-question-mark", OrderStatus.SEM_RESPOSTA),
	WAITING("aguardando", "Aguardando", "clock", OrderStatus.AGUARDANDO),
	CONFIRMED("confirmados", "Confirmados", "check", OrderStatus.CONFIRMADO),
	RELEASED("liberados", "Liberados", "truck", OrderStatus.LIBERADO),
	CLOSED("encerrados", "Encerrados", "archive", OrderStatus.ENTREGUE, OrderStatus.DEVOLVIDO, OrderStatus.CANCELADO);

	final String slug;

	final String title;

	final String icon;

	final Set<OrderStatus> statuses;

	OrderList(String slug, String title, String icon, OrderStatus... statuses) {
		this.slug = slug;
		this.title = title;
		this.icon = icon;
		this.statuses = Set.of(statuses);
	}

	static OrderList named(String slug) {
		return Arrays.stream(values()).filter(list -> list.slug.equals(slug)).findFirst().orElse(UNANSWERED);
	}

	static OrderList containing(OrderStatus status) {
		return Arrays.stream(values()).filter(list -> list.statuses.contains(status)).findFirst().orElseThrow();
	}

}
