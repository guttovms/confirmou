package dev.podeenviar.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.TestClock;
import dev.podeenviar.order.Actor;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;

@ExtendWith(OutputCaptureExtension.class)
class MessageSenderTest extends IntegrationTest {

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
	void sendsEachMessageOnce() {
		sender.sendDue();
		sender.sendDue();

		assertThat(channel.sent()).singleElement().satisfies(delivery -> {
			assertThat(delivery.phone()).isEqualTo("00900000000");
			assertThat(delivery.text()).isEqualTo(message().text());
		});
		assertThat(message().status()).isEqualTo("ENVIADA");
	}

	@Test
	void waitsLongerAfterEachFailureAndThenGivesUp() {
		channel.goDown();
		sender.sendDue();
		assertThat(message().attempts()).isEqualTo(1);

		var attempts = 1;
		for (var minutes : List.of(1, 2, 4, 8)) {
			assertThat(orders.view(number).status()).isEqualTo(OrderStatus.AGUARDANDO);
			clock.advance(Duration.ofMinutes(minutes).minusSeconds(1));
			sender.sendDue();
			assertThat(message().attempts()).isEqualTo(attempts);
			clock.advance(Duration.ofSeconds(1));
			sender.sendDue();
			assertThat(message().attempts()).isEqualTo(++attempts);
		}

		assertThat(message().status()).isEqualTo("FALHOU");
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
		assertThat(orders.view(number).history().getLast()).satisfies(change -> {
			assertThat(change.actor()).isEqualTo(Actor.RELOGIO);
			assertThat(change.detail()).isEqualTo("Mensagem de confirmação não entregue");
		});
	}

	@Test
	void sendsAfterTheChannelComesBack() {
		channel.goDown();
		sender.sendDue();
		channel.reset();
		clock.advance(Duration.ofMinutes(1));
		sender.sendDue();

		assertThat(channel.sent()).hasSize(1);
		assertThat(message().status()).isEqualTo("ENVIADA");
	}

	@Test
	void discardsTheMessageOfAnAnsweredOrder() {
		orders.confirmByShop(number, "Confirmou por telefone");
		sender.sendDue();

		assertThat(channel.sent()).isEmpty();
		assertThat(message().status()).isEqualTo("DESCARTADA");
	}

	@Test
	void sendsAfterACrashBeforeSending() {
		outbox.claimNext();
		sender.sendDue();
		assertThat(channel.sent()).isEmpty();

		clock.advance(MessageOutbox.LEASE);
		sender.sendDue();
		assertThat(channel.sent()).hasSize(1);
	}

	@Test
	void mayRepeatTheSameMessageAfterACrashBeforeRecording() {
		channel.send(outbox.claimNext().orElseThrow());

		clock.advance(MessageOutbox.LEASE);
		sender.sendDue();
		assertThat(channel.sent()).extracting(Delivery::text).containsExactly(message().text(), message().text());
	}

	@Test
	void givesUpWhenEveryAttemptCrashes() {
		for (var attempt = 1; attempt <= 5; attempt++) {
			assertThat(outbox.claimNext()).isPresent();
			clock.advance(MessageOutbox.LEASE);
		}
		sender.sendDue();

		assertThat(channel.sent()).isEmpty();
		assertThat(message().status()).isEqualTo("FALHOU");
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
	}

	@Test
	void ignoresALateFailureFromAnExpiredAttempt() {
		var late = outbox.claimNext().orElseThrow();
		clock.advance(MessageOutbox.LEASE);
		outbox.claimNext();
		outbox.failed(late);

		sender.sendDue();
		assertThat(channel.sent()).isEmpty();
	}

	@Test
	void logsFailuresWithoutPersonalData(CapturedOutput output) {
		channel.goDown();
		sender.sendDue();

		assertThat(output).contains(number).doesNotContain("00900000000", "Maria", message().token());
	}

	private Messages.Row message() {
		return messages.of(number).getFirst();
	}

}
