package dev.confirmou;

import static org.awaitility.Awaitility.await;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

import dev.confirmou.message.Messages;
import dev.confirmou.order.OrderService;
import dev.confirmou.order.OrderStatus;
import dev.confirmou.order.Orders;

@TestPropertySource(properties = { "confirmou.scheduling.enabled=true", "confirmou.scheduling.messages-every=50ms",
		"confirmou.scheduling.deadlines-every=50ms" })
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
