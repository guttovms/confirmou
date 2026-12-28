package dev.podeenviar.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.podeenviar.IntegrationTest;

class ChangeOrderTest extends IntegrationTest {

	@Autowired
	private OrderService service;

	@Autowired
	private OrderRepository orders;

	private String number;

	private String token;

	@BeforeEach
	void createOrder() {
		number = Orders.number();
		service.create(Orders.order(number));
		token = orders.findByNumber(number).orElseThrow().token();
	}

	@Test
	void goesFromConfirmationToDelivery() {
		service.confirmByCustomer(token);
		var released = service.release(number);
		var delivered = service.recordResult(number, OrderStatus.ENTREGUE, null);

		assertThat(released.address().street()).isEqualTo("Rua das Flores");
		assertThat(delivered.status()).isEqualTo(OrderStatus.ENTREGUE);
		assertThat(delivered.history()).extracting(OrderView.Change::to)
			.containsExactly(OrderStatus.AGUARDANDO, OrderStatus.CONFIRMADO, OrderStatus.LIBERADO,
					OrderStatus.ENTREGUE);
		assertThat(delivered.history()).extracting(OrderView.Change::actor)
			.containsExactly(Actor.LOJA, Actor.CLIENTE, Actor.LOJA, Actor.LOJA);
	}

	@Test
	void neverReleasesWithoutConfirmation() {
		assertThatThrownBy(() -> service.release(number))
			.isInstanceOfSatisfying(TransitionDeniedException.class,
					denied -> assertThat(denied.current()).isEqualTo(OrderStatus.AGUARDANDO));
		assertThat(service.view(number).history()).hasSize(1);
	}

	@Test
	void refusesToCancelAfterRelease() {
		service.confirmByCustomer(token);
		service.release(number);

		assertThatThrownBy(() -> service.cancelByCustomer(token)).isInstanceOf(TransitionDeniedException.class);
		assertThat(service.view(number).status()).isEqualTo(OrderStatus.LIBERADO);
	}

	@Test
	void recordsWhyTheShopDecided() {
		var confirmed = service.confirmByShop(number, "Confirmou por telefone");

		assertThat(confirmed.history().getLast().actor()).isEqualTo(Actor.LOJA);
		assertThat(confirmed.history().getLast().detail()).isEqualTo("Confirmou por telefone");
		assertThat(service.cancelByShop(number, "Produto em falta").status()).isEqualTo(OrderStatus.CANCELADO);
	}

	@Test
	void recordsWhyTheParcelCameBack() {
		service.confirmByCustomer(token);
		service.release(number);
		var returned = service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);

		assertThat(returned.status()).isEqualTo(OrderStatus.DEVOLVIDO);
		assertThat(returned.returnReason()).isEqualTo(ReturnReason.RECUSA);
	}

	@Test
	void repeatsWithoutNewHistory() {
		service.confirmByCustomer(token);
		service.confirmByCustomer(token);
		var first = service.release(number);
		var second = service.release(number);
		service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.AUSENCIA);
		var repeated = service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.AUSENCIA);

		assertThat(second).isEqualTo(first);
		assertThat(repeated.history()).hasSize(4);
		assertThatThrownBy(() -> service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.RECUSA))
			.isInstanceOf(TransitionDeniedException.class);
	}

	@Test
	void putsTheCorrectedAddressOnTheLabel() {
		service.confirmByCustomer(token);
		service.correctAddress(token, Orders.correction());
		var address = service.release(number).address();

		assertThat(address.street()).isEqualTo("Rua das Palmeiras");
		assertThat(address.city()).isEqualTo("Cidade Exemplo");
		assertThatThrownBy(() -> service.correctAddress(token, Orders.correction()))
			.isInstanceOf(TransitionDeniedException.class);
	}

	@Test
	void acceptsTheOriginalOrderAgainAfterACorrection() {
		service.correctAddress(token, Orders.correction());
		var repeated = service.create(Orders.order(number));

		assertThat(repeated.created()).isFalse();
		assertThat(repeated.order().address().street()).isEqualTo("Rua das Palmeiras");
	}

	@Test
	void doesNotFindAWrongToken() {
		assertThatThrownBy(() -> service.confirmByCustomer("errado")).isInstanceOf(OrderNotFoundException.class);
	}

}
