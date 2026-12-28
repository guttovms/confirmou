package dev.podeenviar.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.order.OrderNotFoundException;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.Orders;

class MessageWriterTest extends IntegrationTest {

	@Autowired
	private OrderService orders;

	@Autowired
	private TransactionTemplate transactions;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	@BeforeEach
	void setUp() {
		messages = new Messages(jdbc);
	}

	@Test
	void writesOneConfirmationWithTheOrder() {
		var number = Orders.number();
		orders.create(Orders.order(number));
		orders.create(Orders.order(number));

		assertThat(messages.of(number)).singleElement().satisfies(message -> {
			assertThat(message.type()).isEqualTo("CONFIRMACAO");
			assertThat(message.status()).isEqualTo("PENDENTE");
			assertThat(message.text()).contains("Maria", "Loja Exemplo", number, "R$ 159,90",
					"http://localhost:8080/c/");
		});
	}

	@Test
	void sendsALinkThatConfirmsTheOrder() {
		var number = Orders.number();
		orders.create(Orders.order(number));

		orders.confirmByCustomer(messages.of(number).getFirst().token());

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	@Test
	void keepsNeitherWhenTheTransactionFails() {
		var number = Orders.number();
		transactions.executeWithoutResult(tx -> {
			orders.create(Orders.order(number));
			assertThat(messages.of(number)).hasSize(1);
			tx.setRollbackOnly();
		});

		assertThatThrownBy(() -> orders.view(number)).isInstanceOf(OrderNotFoundException.class);
		assertThat(messages.of(number)).isEmpty();
	}

}
