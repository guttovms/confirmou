package dev.podeenviar.confirmation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.message.Messages;
import dev.podeenviar.order.Actor;
import dev.podeenviar.order.Address;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;

@ExtendWith(OutputCaptureExtension.class)
class AnswerOrderTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private OrderService orders;

	@Autowired
	private JdbcClient jdbc;

	private String number;

	private String token;

	@BeforeEach
	void createOrder() {
		number = Orders.number();
		orders.create(Orders.order(number));
		token = new Messages(jdbc).of(number).getFirst().token();
	}

	@Test
	void confirmsOnceEvenWithTwoClicks() {
		assertThat(send("/confirm")).hasRedirectedUrl("/c/" + token);
		assertThat(send("/confirm")).hasRedirectedUrl("/c/" + token);

		var order = orders.view(number);
		assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(order.history()).hasSize(2);
		assertThat(order.history().getLast().actor()).isEqualTo(Actor.CLIENTE);
	}

	@Test
	void cancels() {
		assertThat(send("/cancel")).hasRedirectedUrl("/c/" + token);

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CANCELADO);
	}

	@Test
	void correctsTheAddressAndKeepsWaitingForTheAnswer() {
		assertThat(send("/address", "street", " Rua das Palmeiras ", "streetNumber", "200", "complement", " ",
				"district", "Centro", "postalCode", "00000-001"))
			.hasRedirectedUrl("/c/" + token);

		var order = orders.view(number);
		assertThat(order.address()).isEqualTo(
				new Address("Rua das Palmeiras", "200", null, "Centro", "00000-001", "Cidade Exemplo", "SC"));
		assertThat(order.status()).isEqualTo(OrderStatus.AGUARDANDO);
	}

	@Test
	void explainsWhatIsWrongInTheAddressAndKeepsWhatWasTyped() {
		var before = orders.view(number);

		assertThat(send("/address", "street", "Rua das Palmeiras", "streetNumber", "", "district", "Centro",
				"postalCode", "123"))
			.hasStatus(400)
			.bodyText()
			.contains("Preencha este campo.", "Informe os 8 números do CEP.", "value=\"Rua das Palmeiras\"",
					"value=\"123\"", "aria-describedby=\"postalCode-problem\"");
		assertThat(orders.view(number)).isEqualTo(before);
	}

	@ParameterizedTest
	@ValueSource(strings = { "/confirm", "/cancel", "/address" })
	void tellsTheCustomerWhenTheOrderAlreadyLeft(String action) {
		orders.confirmByCustomer(token);
		orders.release(number);
		var before = orders.view(number);

		assertThat(send(action, "street", "Rua das Palmeiras", "streetNumber", "200", "district", "Centro",
				"postalCode", "00000-001"))
			.hasStatus(409)
			.bodyText()
			.contains("ela não foi aplicada", "Pedido liberado para envio")
			.doesNotContain("Rua das");
		assertThat(orders.view(number)).isEqualTo(before);
	}

	@Test
	void showsTheOrderWhenAnInvalidAddressArrivesTooLate() {
		orders.cancelByCustomer(token);

		assertThat(send("/address", "street", "")).hasRedirectedUrl("/c/" + token);
	}

	@Test
	void doesNotFindInventedLinks() {
		for (var action : List.of("/confirm", "/cancel")) {
			assertThat(mvc.post().uri("/c/codigo-inventado" + action)).hasStatus(404);
		}
	}

	@Test
	void logsNothingAboutTheCustomer(CapturedOutput output) {
		send("/address", "street", "Rua das Palmeiras", "streetNumber", "", "district", "Centro", "postalCode", "123");
		send("/confirm");
		orders.release(number);
		send("/cancel");

		assertThat(output).doesNotContain(token, "Maria", "00900000000", "Rua das");
	}

	private MvcTestResult send(String action, String... fields) {
		var request = mvc.post().uri("/c/" + token + action);
		for (var i = 0; i < fields.length; i += 2) {
			request = request.param(fields[i], fields[i + 1]);
		}
		return request.exchange();
	}

}
