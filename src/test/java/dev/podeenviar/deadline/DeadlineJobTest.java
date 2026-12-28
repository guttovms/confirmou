package dev.podeenviar.deadline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.TestClock;
import dev.podeenviar.message.MessageSender;
import dev.podeenviar.message.Messages;
import dev.podeenviar.message.RecordingChannel;
import dev.podeenviar.order.Actor;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;

class DeadlineJobTest extends IntegrationTest {

	@Autowired
	private DeadlineJob job;

	@Autowired
	private MessageSender sender;

	@Autowired
	private RecordingChannel channel;

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	private String number;

	@BeforeEach
	void createOrder() {
		messages = new Messages(jdbc);
		messages.clear();
		channel.reset();
		number = Orders.number();
		orders.create(Orders.order(number));
	}

	@Test
	void remindsOnceFourHoursAfterSending() {
		sender.sendDue();
		clock.advance(Duration.ofHours(4).minusSeconds(1));
		job.apply();
		assertThat(messages.of(number)).hasSize(1);

		clock.advance(Duration.ofSeconds(1));
		job.apply();
		job.apply();
		sender.sendDue();

		assertThat(messages.of(number)).hasSize(2);
		assertThat(messages.of(number).getLast()).satisfies(reminder -> {
			assertThat(reminder.type()).isEqualTo("LEMBRETE");
			assertThat(reminder.status()).isEqualTo("ENVIADA");
			assertThat(reminder.token()).isEqualTo(messages.of(number).getFirst().token());
		});
	}

	@Test
	void expiresTwentyFourHoursAfterSendingNotAfterCreating() {
		clock.advance(Duration.ofHours(3));
		sender.sendDue();
		clock.advance(Duration.ofHours(24).minusSeconds(1));
		job.apply();
		assertThat(status()).isEqualTo(OrderStatus.AGUARDANDO);

		clock.advance(Duration.ofSeconds(1));
		job.apply();
		assertThat(status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
		assertThat(orders.view(number).history().getLast()).satisfies(change -> {
			assertThat(change.actor()).isEqualTo(Actor.RELOGIO);
			assertThat(change.detail()).isEqualTo("Prazo de resposta vencido");
		});
	}

	@Test
	void neverExpiresAnOrderWhoseMessageWasNotSent() {
		clock.advance(Duration.ofDays(3));
		job.apply();

		assertThat(status()).isEqualTo(OrderStatus.AGUARDANDO);
		assertThat(messages.of(number)).hasSize(1);
	}

	@Test
	void acceptsAnAnswerAfterTheDeadline() {
		sender.sendDue();
		clock.advance(Duration.ofHours(24));
		job.apply();
		orders.confirmByCustomer(messages.of(number).getFirst().token());

		assertThat(status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	@Test
	void leavesAnsweredOrdersAlone() {
		sender.sendDue();
		orders.confirmByCustomer(messages.of(number).getFirst().token());
		clock.advance(Duration.ofHours(24));
		job.apply();

		assertThat(status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(messages.of(number)).hasSize(1);
	}

	@Test
	void expiresWithoutReminderWhenTheSystemWasOff() {
		sender.sendDue();
		clock.advance(Duration.ofHours(30));
		job.apply();

		assertThat(status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
		assertThat(messages.of(number)).hasSize(1);
	}

	@Test
	void discardsTheReminderWhenTheAnswerComesFirst() {
		remind();
		orders.confirmByCustomer(messages.of(number).getFirst().token());
		sender.sendDue();

		assertThat(messages.of(number).getLast().status()).isEqualTo("DESCARTADA");
	}

	@Test
	void keepsTheDeadlineWhenTheReminderFails() {
		remind();
		channel.goDown();
		for (var attempt = 1; attempt <= 5; attempt++) {
			sender.sendDue();
			clock.advance(Duration.ofMinutes(10));
		}

		assertThat(messages.of(number).getLast().status()).isEqualTo("FALHOU");
		assertThat(status()).isEqualTo(OrderStatus.AGUARDANDO);
		clock.advance(Duration.ofHours(20));
		job.apply();
		assertThat(status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
	}

	private void remind() {
		sender.sendDue();
		clock.advance(Duration.ofHours(4));
		job.apply();
	}

	private OrderStatus status() {
		return orders.view(number).status();
	}

}
