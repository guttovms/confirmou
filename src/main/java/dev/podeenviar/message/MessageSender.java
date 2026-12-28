package dev.podeenviar.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class MessageSender {

	private static final Logger log = LoggerFactory.getLogger(MessageSender.class);

	private final MessageOutbox outbox;

	private final Channel channel;

	MessageSender(MessageOutbox outbox, Channel channel) {
		this.outbox = outbox;
		this.channel = channel;
	}

	public void sendDue() {
		for (var next = outbox.claimNext(); next.isPresent(); next = outbox.claimNext()) {
			deliver(next.get());
		}
	}

	private void deliver(Delivery delivery) {
		try {
			channel.send(delivery);
		}
		catch (RuntimeException exception) {
			log.warn("message for order {} failed on attempt {}: {}", delivery.orderNumber(), delivery.attempt(),
					exception.getClass().getSimpleName());
			outbox.failed(delivery);
			return;
		}
		outbox.sent(delivery);
	}

}
