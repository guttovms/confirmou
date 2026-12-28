package dev.podeenviar.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.Race;

class OrderConcurrencyTest extends IntegrationTest {

	@Autowired
	private OrderService service;

	@Autowired
	private OrderRepository orders;

	@RepeatedTest(100)
	void createsOneOrderWhenSentTwice() throws Exception {
		var request = Orders.order(Orders.number());

		var race = Race.between(() -> service.create(request), () -> service.create(request));

		assertThat(List.of(race.first().value().created(), race.second().value().created()))
			.containsExactlyInAnyOrder(true, false);
		assertThat(service.view(request.number()).history()).hasSize(1);
	}

	@RepeatedTest(100)
	void letsOnlyOneOfCancelAndReleaseWin() throws Exception {
		var number = confirmedOrder();
		var token = tokenOf(number);

		var race = Race.between(() -> {
			service.cancelByCustomer(token);
			return null;
		}, () -> service.release(number));

		var winner = race.first().succeeded() ? OrderStatus.CANCELADO : OrderStatus.LIBERADO;
		var loser = race.first().succeeded() ? race.second() : race.first();
		var order = service.view(number);
		assertThat(race.first().succeeded()).isNotEqualTo(race.second().succeeded());
		assertThat(loser.denied().current()).isEqualTo(winner);
		assertThat(order.status()).isEqualTo(winner);
		assertThat(order.history()).extracting(OrderView.Change::to)
			.containsExactly(OrderStatus.AGUARDANDO, OrderStatus.CONFIRMADO, winner);
	}

	@RepeatedTest(100)
	void neverPrintsALabelWithAnAddressTheCustomerReplaced() throws Exception {
		var number = confirmedOrder();
		var token = tokenOf(number);

		var race = Race.between(() -> {
			service.correctAddress(token, Orders.correction());
			return null;
		}, () -> service.release(number));

		var expected = race.first().succeeded() ? "Rua das Palmeiras" : "Rua das Flores";
		assertThat(race.second().succeeded()).isTrue();
		assertThat(race.second().value().address().street()).isEqualTo(expected);
		assertThat(service.view(number).address().street()).isEqualTo(expected);
	}

	@RepeatedTest(100)
	void neverShowsAStatusThatContradictsTheHistory() throws Exception {
		var number = confirmedOrder();

		var race = Race.between(() -> {
			service.release(number);
			return service.recordResult(number, OrderStatus.ENTREGUE, null);
		}, () -> {
			var seen = new ArrayList<OrderView>();
			do {
				seen.add(service.view(number));
				seen.add(service.create(Orders.order(number)).order());
			}
			while (seen.getLast().status() != OrderStatus.ENTREGUE);
			return seen;
		});

		assertThat(race.second().value())
			.allSatisfy(order -> assertThat(order.history().getLast().to()).isEqualTo(order.status()));
	}

	private String confirmedOrder() {
		var number = Orders.number();
		service.create(Orders.order(number));
		service.confirmByCustomer(tokenOf(number));
		return number;
	}

	private String tokenOf(String number) {
		return orders.findByNumber(number).orElseThrow().token();
	}

}
