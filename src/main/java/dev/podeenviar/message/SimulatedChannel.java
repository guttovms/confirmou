package dev.podeenviar.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class SimulatedChannel implements Channel {

	private static final Logger log = LoggerFactory.getLogger(SimulatedChannel.class);

	@Override
	public void send(Delivery delivery) {
		log.info("simulated message for order {}", delivery.orderNumber());
	}

}
