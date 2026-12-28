package dev.podeenviar;

import static org.awaitility.Awaitility.await;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

import dev.podeenviar.message.Messages;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;

@TestPropertySource(properties = { "podeenviar.scheduling.enabled=true", "podeenviar.scheduling.messages-every=50ms",
		"podeenviar.scheduling.deadlines-every=50ms" })
class SchedulingTest extends IntegrationTest {

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void sendsRemindsAndExpiresByItself() {
		var messages = new Messages(jdbc);
		var number = Orders.number();
		orders.create(Orders.order(number));
		await().atMost(Duration.ofSeconds(10))
			.until(() -> messages.of(number).getFirst().status().equals("ENVIADA"));

		clock.advance(Duration.ofHours(4));
		await().atMost(Duration.ofSeconds(10))
			.until(() -> messages.of(number).size() == 2 && messages.of(number).getLast().status().equals("ENVIADA"));

		clock.advance(Duration.ofHours(20));
		await().atMost(Duration.ofSeconds(10))
			.until(() -> orders.view(number).status() == OrderStatus.SEM_RESPOSTA);
	}

}
