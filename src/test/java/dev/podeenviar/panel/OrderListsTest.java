package dev.podeenviar.panel;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;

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
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;
import dev.podeenviar.order.ReturnReason;

@WithMockUser
class OrderListsTest extends IntegrationTest {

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

	@BeforeEach
	void clear() {
		new Messages(jdbc).clear();
		channel.reset();
	}

	@Test
	void opensWithTheOrdersThatNeedADecision() {
		var late = create();
		sender.sendDue();
		clock.advance(Duration.ofHours(24));
		deadlines.apply();
		clock.advance(Duration.ofHours(2));
		var waiting = create();

		assertThat(open("")).hasStatusOk()
			.bodyText()
			.contains(late, "Maria", "Luminária de mesa", "R$ 159,90", "Prazo de resposta vencido", "há 2 h")
			.doesNotContain(waiting);
		assertThat(count("sem-resposta")).isEqualTo(1);
		assertThat(count("aguardando")).isEqualTo(1);
		assertThat(count("encerrados")).isZero();
	}

	@Test
	void separatesOrdersBySituation() {
		var waiting = create();
		var confirmed = create();
		orders.confirmByShop(confirmed, "Confirmou por telefone");
		var released = release();
		var returned = release();
		orders.recordResult(returned, OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		var canceled = create();
		orders.cancelByShop(canceled, "Sem estoque");

		assertThat(open("?list=aguardando")).bodyText().contains(waiting).doesNotContain(confirmed, released);
		assertThat(open("?list=confirmados")).bodyText().contains(confirmed).doesNotContain(waiting, released);
		assertThat(open("?list=liberados")).bodyText().contains(released).doesNotContain(confirmed, returned);
		assertThat(open("?list=encerrados")).bodyText()
			.contains(returned, "Devolvido: recusa", canceled, "Cancelado")
			.doesNotContain(released);
		assertThat(count("encerrados")).isEqualTo(2);
	}

	@Test
	void showsTheNumbersAndSaysWhenThereAreNone() {
		assertThat(open("")).bodyText().contains("Nenhum pedido aqui.", "sem dados", "R$ 0,00");

		orders.recordResult(release(), OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		orders.recordResult(release(), OrderStatus.ENTREGUE, null);
		orders.recordResult(release(), OrderStatus.ENTREGUE, null);

		assertThat(open("")).bodyText().contains("33,3%", "1 de 3 pedidos", "R$ 47,00");
	}

	@Test
	void splitsLongListsInPages() {
		for (var i = 0; i < PanelQueries.PAGE_SIZE + 1; i++) {
			create();
		}

		assertThat(rows("?list=aguardando")).isEqualTo(PanelQueries.PAGE_SIZE);
		assertThat(open("?list=aguardando")).bodyText().contains("Mais antigos").doesNotContain("Mais recentes");
		assertThat(rows("?list=aguardando&page=1")).isEqualTo(1);
		assertThat(open("?list=aguardando&page=1")).bodyText().contains("Mais recentes").doesNotContain("Mais antigos");
		assertThat(rows("?list=aguardando&page=-1")).isEqualTo(PanelQueries.PAGE_SIZE);
	}

	@Test
	void givesEachConnectionBackToTheDatabasePool() {
		create();

		for (var visit = 0; visit < 20; visit++) {
			assertThat(open("")).hasStatusOk();
		}
	}

	@Test
	void fallsBackToTheFirstListWhenTheNameIsUnknown() {
		assertThat(open("?list=inventada")).hasStatusOk().bodyText().contains("<h1>Sem resposta</h1>");
	}

	private long count(String list) {
		var item = Pattern.compile("list=" + list + "\".*?<b>(\\d+)</b>", Pattern.DOTALL).matcher(body(""));
		assertThat(item.find()).isTrue();
		return Long.parseLong(item.group(1));
	}

	private long rows(String query) {
		return Pattern.compile("href=\"/panel/orders/").matcher(body(query)).results().count();
	}

	private String body(String query) {
		return new String(open(query).getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
	}

	private MvcTestResult open(String query) {
		return mvc.get().uri("/panel/orders" + query).exchange();
	}

	private String release() {
		var number = create();
		orders.confirmByShop(number, "Confirmou por telefone");
		orders.release(number);
		return number;
	}

	private String create() {
		var number = Orders.number();
		orders.create(Orders.order(number));
		return number;
	}

}
