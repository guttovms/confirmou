package dev.podeenviar.message;

import java.time.Clock;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.podeenviar.order.OrderCreated;

@Component
class MessageWriter {

	private final MessageRepository messages;

	private final MessageTexts texts;

	private final Clock clock;

	MessageWriter(MessageRepository messages, MessageTexts texts, Clock clock) {
		this.messages = messages;
		this.texts = texts;
		this.clock = clock;
	}

	@EventListener
	@Transactional(propagation = Propagation.MANDATORY)
	void writeConfirmation(OrderCreated event) {
		var order = event.order();
		messages.save(new Message(order.id(), MessageType.CONFIRMACAO, texts.confirmation(order), clock.instant()));
	}

}
