package dev.podeenviar.confirmation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.message.Messages;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;

class ViewOrderTest extends IntegrationTest {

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
	void showsWhatTheCustomerNeedsToDecide() {
		assertThat(open("")).hasStatusOk()
			.bodyText()
			.contains("Loja Exemplo", "Maria, confirma seu pedido?", "Luminária de mesa", "R$ 159,90",
					"Rua das Flores, 100", "Cidade Exemplo, SC", "Confirmar pedido");
	}

	@Test
	void neverChangesTheOrderWhenOpened() {
		for (var path : new String[] { "", "/cancel", "/address", "/confirm" }) {
			open(path);
			mvc.method(HttpMethod.HEAD).uri("/c/" + token + path).exchange();
		}

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.AGUARDANDO);
		assertThat(orders.view(number).history()).hasSize(1);
	}

	@Test
	void fillsTheFormWithTheCurrentAddress() {
		assertThat(open("/address")).hasStatusOk()
			.bodyText()
			.contains("value=\"Rua das Flores\"", "value=\"100\"", "value=\"Centro\"", "value=\"00000-000\"",
					"Cidade Exemplo, SC");
	}

	@Test
	void asksBeforeCanceling() {
		assertThat(open("/cancel")).hasStatusOk().bodyText().contains("Cancelar o pedido?", "Sim, cancelar");
	}

	@Test
	void hidesTheAddressAfterTheRelease() {
		orders.confirmByCustomer(token);
		assertThat(open("")).bodyText().contains("Pedido confirmado", "Rua das Flores", "Cancelar pedido");

		orders.release(number);
		assertThat(open("")).hasStatusOk()
			.bodyText()
			.contains("Pedido liberado para envio", "R$ 159,90")
			.doesNotContain("Rua das Flores", "00000-000", "<form", "Cancelar", "Corrigir");
	}

	@Test
	void stopsAskingForPaymentAfterCanceling() {
		assertThat(open("")).bodyText().contains("Pagar na entrega").doesNotContain("Total do pedido");

		orders.cancelByCustomer(token);

		assertThat(open("")).bodyText().contains("Total do pedido").doesNotContain("Pagar na entrega");
	}

	@Test
	void hidesTheAddressAfterCanceling() {
		orders.cancelByCustomer(token);

		assertThat(open("")).bodyText()
			.contains("Pedido cancelado")
			.doesNotContain("Rua das Flores", "<form", "Corrigir");
	}

	@ParameterizedTest
	@ValueSource(strings = { "/cancel", "/address" })
	void goesBackToTheOrderWhenItCannotChangeAnymore(String path) {
		orders.confirmByCustomer(token);
		orders.release(number);

		assertThat(open(path)).hasRedirectedUrl("/c/" + token);
	}

	@Test
	void reopensTheOrderFromTheAddressOfARefusedAnswer() {
		assertThat(open("/confirm")).hasRedirectedUrl("/c/" + token);
	}

	@Test
	void answersInHtmlWhenTheLinkDoesNotExist() {
		assertThat(mvc.get().uri("/c/codigo-inventado")).hasStatus(404)
			.hasContentTypeCompatibleWith("text/html")
			.bodyText()
			.contains("Não encontramos esta página");
	}

	@Test
	void keepsThePagePrivate() {
		var response = open("").getResponse();

		assertThat(response.getHeader("Cache-Control")).contains("no-store");
		assertThat(response.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
		assertThat(response.getHeader("X-Robots-Tag")).contains("noindex");
		assertThat(response.getHeader("Set-Cookie")).isNull();
		assertThat(open("").getRequest().getSession(false)).isNull();
	}

	@Test
	void writesTheNameAsTextNotAsCode() {
		var other = Orders.number();
		orders.create(Orders.orderFrom(other, "<script>alert(1)</script>"));
		var link = new Messages(jdbc).of(other).getFirst().token();

		assertThat(mvc.get().uri("/c/" + link)).bodyText()
			.contains("&lt;script&gt;alert(1)&lt;/script&gt;")
			.doesNotContain("<script>alert");
	}

	private MvcTestResult open(String path) {
		return mvc.get().uri("/c/" + token + path).exchange();
	}

}
