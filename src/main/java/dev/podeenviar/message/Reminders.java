package dev.podeenviar.message;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.podeenviar.order.OrderService;

@Component
public class Reminders {

	private final MessageRepository messages;

	private final MessageTexts texts;

	private final OrderService orders;

	private final Clock clock;

	Reminders(MessageRepository messages, MessageTexts texts, OrderService orders, Clock clock) {
		this.messages = messages;
		this.texts = texts;
		this.orders = orders;
		this.clock = clock;
	}

	public List<Long> unansweredSince(Instant limit) {
		return messages.findUnansweredSince(limit);
	}

	public List<Long> unremindedSince(Instant limit) {
		return messages.findUnremindedSince(limit);
	}

	@Transactional
	public void write(Long orderId) {
		orders.lockWaiting(orderId)
			.filter(order -> !messages.existsByOrderIdAndType(orderId, MessageType.LEMBRETE))
			.ifPresent(order -> messages
				.save(new Message(orderId, MessageType.LEMBRETE, texts.reminder(order), clock.instant())));
	}

}
