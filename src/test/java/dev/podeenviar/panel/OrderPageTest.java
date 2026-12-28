package dev.podeenviar.panel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.TestClock;
import dev.podeenviar.deadline.DeadlineJob;
import dev.podeenviar.message.MessageSender;
import dev.podeenviar.message.Messages;
import dev.podeenviar.message.RecordingChannel;
import dev.podeenviar.order.Actor;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;

@WithMockUser
class OrderPageTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private OrderService orders;

	@Autowired
	private MessageSender sender;

	@Autowired
	private DeadlineJob deadlines;

	@Autowired
	private RecordingChannel channel;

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
	void showsTheOrderAndEverythingThatHappened() {
		clock.advance(Duration.ofMinutes(1));
		sender.sendDue();
		clock.advance(Duration.ofMinutes(1));
		orders.correctAddress(token(), Orders.correction());
		clock.advance(Duration.ofHours(4));
		deadlines.apply();
		sender.sendDue();
		clock.advance(Duration.ofHours(20));
		deadlines.apply();

		assertThat(open()).hasStatusOk()
			.bodyText()
			.contains("Pedido " + number, "Maria, (00) 90000-0000", "1 × Luminária de mesa", "R$ 159,90",
					"Rua das Palmeiras, 200", "R$ 23,50 ida e R$ 23,50 volta")
			.containsSubsequence("Pedido recebido", "Confirmação enviada", "Endereço corrigido", "Lembrete enviado",
					"Prazo de resposta vencido");
	}

	@Test
	void confirmsWithTheReasonInTheHistory() {
		assertThat(decide("CONFIRMAR", "Confirmou por <b>telefone</b>")).hasRedirectedUrl("/panel/orders/" + number);

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(orders.view(number).history().getLast().actor()).isEqualTo(Actor.LOJA);
		assertThat(open()).bodyText().contains("Confirmou por &lt;b&gt;telefone&lt;/b&gt;");
	}

	@Test
	void cancels() {
		assertThat(decide("CANCELAR", "Sem estoque")).hasRedirectedUrl("/panel/orders/" + number);

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CANCELADO);
	}

	@Test
	void asksForTheReason() {
		assertThat(decide("CANCELAR", "  ")).hasStatus(400)
			.bodyText()
			.contains("Preencha este campo.")
			.doesNotContain("O pedido mudou");

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.AGUARDANDO);
	}

	@Test
	void offersOnlyWhatTheOrderAccepts() {
		assertThat(open()).bodyText()
			.contains("value=\"CONFIRMAR\"", "value=\"CANCELAR\"", "name=\"seen\" value=\"AGUARDANDO\"");

		orders.confirmByCustomer(token());
		assertThat(open()).bodyText().contains("value=\"CANCELAR\"").doesNotContain("value=\"CONFIRMAR\"");

		orders.release(number);
		assertThat(open()).bodyText().doesNotContain("value=\"CANCELAR\"", "value=\"CONFIRMAR\"");
	}

	@Test
	void doesNotOverrideTheCustomerWhoAnsweredFirst() {
		orders.cancelByCustomer(token());

		var answer = decide("CONFIRMAR", "Confirmou por telefone");

		assertThat(answer).hasRedirectedUrl("/panel/orders/" + number);
		assertThat(answer).flash().containsEntry("denied", true);
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CANCELADO);
		assertThat(mvc.get().uri("/panel/orders/" + number).flashAttr("denied", true)).bodyText()
			.contains("O pedido mudou antes da sua decisão");
	}

	@Test
	void stopsShowingAnAmountToReceiveAfterCanceling() {
		assertThat(open()).bodyText().contains("a pagar na entrega");

		orders.cancelByCustomer(token());

		assertThat(open()).bodyText().contains("R$").doesNotContain("a pagar na entrega");
	}

	@Test
	void doesNotCancelASaleConfirmedAfterThePageWasOpened() {
		orders.confirmByCustomer(token());

		assertThat(decide("CANCELAR", "Não respondeu")).flash().containsEntry("denied", true);
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	@Test
	void warnsAboutTheChangeEvenWhenTheReasonIsMissing() {
		orders.confirmByCustomer(token());

		assertThat(decide("CANCELAR", "  ")).hasStatus(400)
			.bodyText()
			.contains("O pedido mudou antes da sua decisão", "Preencha este campo.");
	}

	@Test
	void acceptsTheDecisionWhenOnlyTheDeadlinePassed() {
		sender.sendDue();
		clock.advance(Duration.ofHours(25));
		deadlines.apply();
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);

		assertThat(decide("CONFIRMAR", "Confirmou por telefone")).flash().isEmpty();
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	@Test
	void acceptsTheSecondClickOfTheSameDecision() {
		decide("CONFIRMAR", "Confirmou por telefone");

		assertThat(decide("CONFIRMAR", "Confirmou por telefone")).flash().isEmpty();
		assertThat(orders.view(number).history()).hasSize(2);
	}

	@Test
	void acceptsAReasonWrittenInSeveralLines() {
		assertThat(decide("CONFIRMAR", "Falei com a cliente.\r\n\r\nEla confirmou.\r\n"))
			.hasRedirectedUrl("/panel/orders/" + number);

		assertThat(orders.view(number).history().getLast().detail()).isEqualTo("Falei com a cliente. Ela confirmou.");
	}

	@Test
	void reopensTheOrderFromTheAddressOfARefusedDecision() {
		assertThat(mvc.get().uri("/panel/orders/" + number + "/decision"))
			.hasRedirectedUrl("/panel/orders/" + number);
	}

	@Test
	void answersInHtmlWhenTheOrderDoesNotExist() {
		assertThat(mvc.get().uri("/panel/orders/inventado")).hasStatus(404)
			.bodyText()
			.contains("Não encontramos esta página");
	}

	private MvcTestResult open() {
		return mvc.get().uri("/panel/orders/" + number).exchange();
	}

	private MvcTestResult decide(String decision, String reason) {
		return mvc.post()
			.uri("/panel/orders/" + number + "/decision")
			.param("decision", decision)
			.param("reason", reason)
			.param("seen", "AGUARDANDO")
			.with(csrf())
			.exchange();
	}

	private String token() {
		return messages.of(number).getFirst().token();
	}

}
