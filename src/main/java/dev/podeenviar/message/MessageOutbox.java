package dev.podeenviar.message;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.podeenviar.order.OrderService;

@Component
class MessageOutbox {

	static final Duration LEASE = Duration.ofMinutes(2);

	private final MessageRepository messages;

	private final OrderService orders;

	private final MessageProperties properties;

	private final Clock clock;

	MessageOutbox(MessageRepository messages, OrderService orders, MessageProperties properties, Clock clock) {
		this.messages = messages;
		this.orders = orders;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional
	Optional<Delivery> claimNext() {
		var now = clock.instant();
		for (var due = messages.lockNextDue(now); due.isPresent(); due = messages.lockNextDue(now)) {
			var message = due.get();
			var order = orders.lockWaiting(message.orderId());
			if (order.isEmpty()) {
				message.discard();
			}
			else if (message.attempts() >= properties.maxAttempts()) {
				giveUp(message);
			}
			else {
				message.claimUntil(now.plus(LEASE));
				return Optional.of(new Delivery(message.id(), message.attempts(), order.get().number(),
						order.get().customerPhone(), message.text()));
			}
			messages.flush();
		}
		return Optional.empty();
	}

	@Transactional
	void sent(Delivery delivery) {
		messages.findForChangeById(delivery.messageId())
			.filter(Message::isPending)
			.ifPresent(message -> message.markSent(clock.instant()));
	}

	@Transactional
	void failed(Delivery delivery) {
		messages.findForChangeById(delivery.messageId())
			.filter(message -> message.isPending() && message.attempts() == delivery.attempt())
			.ifPresent(message -> {
				if (message.attempts() >= properties.maxAttempts()) {
					giveUp(message);
				}
				else {
					message.retryAt(clock.instant().plus(properties.delayAfter(message.attempts())));
				}
			});
	}

	private void giveUp(Message message) {
		message.markFailed();
		if (message.type() == MessageType.CONFIRMACAO) {
			orders.expire(message.orderId(), "Mensagem de confirmação não entregue");
		}
	}

}
