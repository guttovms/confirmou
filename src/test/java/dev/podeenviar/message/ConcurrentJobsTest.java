package dev.podeenviar.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.Race;
import dev.podeenviar.TestClock;
import dev.podeenviar.deadline.DeadlineJob;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.OrderView;
import dev.podeenviar.order.Orders;

class ConcurrentJobsTest extends IntegrationTest {

	@Autowired
	private DeadlineJob deadlines;

	@Autowired
	private MessageSender sender;

	@Autowired
	private MessageOutbox outbox;

	@Autowired
	private RecordingChannel channel;

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	@BeforeEach
	void clear() {
		messages = new Messages(jdbc);
		messages.clear();
		channel.reset();
	}

	@RepeatedTest(100)
	void writesOneMessageWhenTheOrderIsSentTwice() throws Exception {
		var request = Orders.order(Orders.number());

		Race.between(() -> orders.create(request), () -> orders.create(request));

		assertThat(messages.of(request.number())).hasSize(1);
	}

	@RepeatedTest(100)
	void sendsOnceWithTwoSenders() throws Exception {
		orders.create(Orders.order(Orders.number()));

		Race.between(sender::sendDue, sender::sendDue);

		assertThat(channel.sent()).hasSize(1);
	}

	@RepeatedTest(100)
	void remindsOnceWithTwoJobs() throws Exception {
		var number = sentOrder();
		clock.advance(Duration.ofHours(4));

		Race.between(deadlines::apply, deadlines::apply);

		assertThat(messages.of(number)).hasSize(2);
	}

	@RepeatedTest(100)
	void neverLosesAnAnswerThatArrivesAtTheDeadline() throws Exception {
		var number = sentOrder();
		var token = messages.of(number).getFirst().token();
		clock.advance(Duration.ofHours(24));

		var race = Race.between(() -> orders.confirmByCustomer(token), deadlines::apply);

		var order = orders.view(number);
		assertThat(race.first().succeeded()).isTrue();
		assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(order.history()).extracting(OrderView.Change::to)
			.isIn(List.of(OrderStatus.AGUARDANDO, OrderStatus.CONFIRMADO),
					List.of(OrderStatus.AGUARDANDO, OrderStatus.SEM_RESPOSTA, OrderStatus.CONFIRMADO));
	}

	@RepeatedTest(100)
	void neverLosesAnAnswerWhenSendingGivesUp() throws Exception {
		var number = Orders.number();
		orders.create(Orders.order(number));
		var token = messages.of(number).getFirst().token();
		for (var attempt = 1; attempt <= 5; attempt++) {
			outbox.claimNext();
			clock.advance(MessageOutbox.LEASE);
		}

		var race = Race.between(() -> orders.confirmByCustomer(token), sender::sendDue);

		assertThat(race.first().succeeded()).isTrue();
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	private String sentOrder() {
		var number = Orders.number();
		orders.create(Orders.order(number));
		sender.sendDue();
		return number;
	}

}
