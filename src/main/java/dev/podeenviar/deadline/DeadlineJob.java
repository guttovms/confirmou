package dev.podeenviar.deadline;

import java.time.Clock;

import org.springframework.stereotype.Component;

import dev.podeenviar.message.Reminders;
import dev.podeenviar.order.OrderService;

@Component
public class DeadlineJob {

	private final Reminders reminders;

	private final OrderService orders;

	private final DeadlineProperties properties;

	private final Clock clock;

	DeadlineJob(Reminders reminders, OrderService orders, DeadlineProperties properties, Clock clock) {
		this.reminders = reminders;
		this.orders = orders;
		this.properties = properties;
		this.clock = clock;
	}

	public void apply() {
		var now = clock.instant();
		for (var id : reminders.unansweredSince(now.minus(properties.expireAfter()))) {
			orders.expire(id, "Prazo de resposta vencido");
		}
		for (var id : reminders.unremindedSince(now.minus(properties.reminderAfter()))) {
			reminders.write(id);
		}
	}

}
