package dev.podeenviar.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;

@DirtiesContext
class DemoPageTest extends DemoTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private DemoPhone phone;

	@Autowired
	private OrderService orders;

	private String number;

	@BeforeEach
	void placeOrder() {
		number = post("/demo/orders").getResponse().getRedirectedUrl().replace("/demo?order=", "");
	}

	@Test
	void deliversTheMessageWithTheRealLink() {
		var link = phone.messages(number).getFirst().link();

		assertThat(open(number)).hasStatusOk()
			.bodyText()
			.contains("Recebemos o pedido " + number, "href=\"" + link + "\"", ">Aguardando<");
		assertThat(mvc.get().uri(link)).hasStatusOk().bodyText().contains("confirma seu pedido?");
	}

	@Test
	void showsTheReminderAndTheEndOfTheDeadlineWhenTheTimeMoves() {
		assertThat(post("/demo/clock?step=HOURS&order=" + number)).hasRedirectedUrl("/demo?order=" + number);
		assertThat(phone.messages(number)).hasSize(2);
		assertThat(open(number)).bodyText().contains("ainda espera sua resposta");

		post("/demo/clock?step=DAY&order=" + number);
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
	}

	@Test
	void remindsBeforeTheDeadlineEvenWhenAWholeDayPasses() {
		post("/demo/clock?step=DAY&order=" + number);

		assertThat(phone.messages(number)).hasSize(2);
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
	}

	@Test
	void opensTheNewestOrderWhenNoneIsChosen() {
		assertThat(mvc.get().uri("/demo")).bodyText().contains("Recebemos o pedido " + number);
	}

	@Test
	void doesNotFindAnOrderThatDoesNotExist() {
		assertThat(open("inventado")).hasStatus(404);
	}

	@Test
	void refusesFormsSentByOtherSites() {
		assertThat(mvc.post().uri("/demo/orders")).hasStatus(403);
	}

	private MvcTestResult open(String number) {
		return mvc.get().uri("/demo?order=" + number).exchange();
	}

	private MvcTestResult post(String path) {
		return mvc.post().uri(path).with(csrf()).exchange();
	}

}
