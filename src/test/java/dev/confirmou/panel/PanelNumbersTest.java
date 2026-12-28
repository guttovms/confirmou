package dev.confirmou.panel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.confirmou.IntegrationTest;
import dev.confirmou.message.Messages;
import dev.confirmou.order.OrderService;
import dev.confirmou.order.OrderStatus;
import dev.confirmou.order.Orders;
import dev.confirmou.order.ReturnReason;
import dev.confirmou.panel.PanelQueries.Numbers;

class PanelNumbersTest extends IntegrationTest {

	private static final long FREIGHT = 2350 + 2350;

	@Autowired
	private PanelQueries queries;

	@Autowired
	private OrderService orders;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	@BeforeEach
	void clear() {
		messages = new Messages(jdbc);
		messages.clear();
	}

	@Test
	void startsWithNothing() {
		assertThat(queries.numbers()).isEqualTo(new Numbers(0, 0, 0, 0, 0));
	}

	@Test
	void countsOnlyWhatEachNumberPromises() {
		for (var i = 0; i < 5; i++) {
			finish(OrderStatus.ENTREGUE, null);
		}
		finish(OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		finish(OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		finish(OrderStatus.DEVOLVIDO, ReturnReason.AUSENCIA);
		orders.cancelByCustomer(token(create()));
		var confirmed = create();
		orders.confirmByCustomer(token(confirmed));
		orders.cancelByCustomer(token(confirmed));
		orders.cancelByShop(create(), "Sem estoque");
		release();
		create();

		assertThat(queries.numbers()).isEqualTo(new Numbers(8, 3, 2, 3 * FREIGHT, 2 * FREIGHT));
	}

	private void finish(OrderStatus result, ReturnReason reason) {
		orders.recordResult(release(), result, reason);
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

	private String token(String number) {
		return messages.of(number).getFirst().token();
	}

}
