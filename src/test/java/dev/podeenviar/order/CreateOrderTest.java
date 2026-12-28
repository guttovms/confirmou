package dev.podeenviar.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.podeenviar.IntegrationTest;

class CreateOrderTest extends IntegrationTest {

	@Autowired
	private OrderService service;

	@Autowired
	private OrderRepository orders;

	@Test
	void startsWaitingWithOneHistoryLine() {
		var result = service.create(Orders.order(Orders.number()));

		assertThat(result.created()).isTrue();
		assertThat(result.order().status()).isEqualTo(OrderStatus.AGUARDANDO);
		assertThat(result.order().items()).containsExactly(new OrderItem("Luminária de mesa", 1));
		assertThat(result.order().history()).singleElement().satisfies(change -> {
			assertThat(change.from()).isNull();
			assertThat(change.to()).isEqualTo(OrderStatus.AGUARDANDO);
			assertThat(change.actor()).isEqualTo(Actor.LOJA);
		});
	}

	@Test
	void returnsTheSameOrderWhenRepeated() {
		var request = Orders.order(Orders.number());
		var first = service.create(request);
		var second = service.create(request);

		assertThat(second.created()).isFalse();
		assertThat(second.order()).isEqualTo(first.order());
	}

	@Test
	void refusesTheSameNumberWithOtherContent() {
		var number = Orders.number();
		service.create(Orders.order(number, 15990L));

		assertThatThrownBy(() -> service.create(Orders.order(number, 9990L)))
			.isInstanceOf(ContentConflictException.class);
	}

	@Test
	void givesEachOrderALongRandomToken() {
		var one = Orders.number();
		var other = Orders.number();
		service.create(Orders.order(one));
		service.create(Orders.order(other));

		var token = orders.findByNumber(one).orElseThrow().token();
		assertThat(token).matches("[A-Za-z0-9_-]{43}");
		assertThat(token).isNotEqualTo(orders.findByNumber(other).orElseThrow().token());
	}

	@Test
	void failsToShowAnUnknownOrder() {
		assertThatThrownBy(() -> service.view("nao-existe")).isInstanceOf(OrderNotFoundException.class);
	}

}
