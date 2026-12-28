package dev.podeenviar.demo;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.podeenviar.deadline.DeadlineJob;
import dev.podeenviar.message.MessageSender;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.ReturnReason;

@Component
@Profile("demo")
class DemoHistory implements SmartInitializingSingleton {

	private static final Logger log = LoggerFactory.getLogger(DemoHistory.class);

	private static final int ORDERS = 1000;

	private static final Duration LENGTH = Duration.ofDays(30);

	private record Step(Instant at, int sequence, Runnable action) {

	}

	private final PriorityQueue<Step> steps = new PriorityQueue<>(
			Comparator.comparing(Step::at).thenComparing(Step::sequence));

	private final Random random = new Random(2026);

	private final DemoClock clock;

	private final DemoOrders orders;

	private final DemoPhone phone;

	private final OrderService service;

	private final MessageSender sender;

	private final DeadlineJob deadlines;

	private final JdbcClient jdbc;

	private int sequence;

	DemoHistory(DemoClock clock, DemoOrders orders, DemoPhone phone, OrderService service, MessageSender sender,
			DeadlineJob deadlines, JdbcClient jdbc) {
		this.clock = clock;
		this.orders = orders;
		this.phone = phone;
		this.service = service;
		this.sender = sender;
		this.deadlines = deadlines;
		this.jdbc = jdbc;
	}

	@Override
	public void afterSingletonsInstantiated() {
		if (jdbc.sql("select exists (select 1 from orders)").query(Boolean.class).single()) {
			throw new IllegalStateException("O perfil demo só roda em um banco vazio, "
					+ "para não misturar pedidos inventados com pedidos reais.");
		}
		var end = clock.instant();
		var start = end.minus(LENGTH);
		for (var hour = start; hour.isBefore(end); hour = hour.plus(Duration.ofHours(1))) {
			at(hour, this::runJobs);
		}
		for (var order = 0; order < ORDERS; order++) {
			at(start.plusSeconds(random.nextLong(LENGTH.toSeconds())), this::placeOrder);
		}
		while (!steps.isEmpty() && !steps.peek().at().isAfter(end)) {
			var step = steps.poll();
			clock.holdAt(step.at());
			step.action().run();
		}
		steps.clear();
		clock.release();
		log.info("demo ready with {} fictional orders", ORDERS);
	}

	private void runJobs() {
		deadlines.apply();
		sender.sendDue();
	}

	private void placeOrder() {
		var number = service.create(orders.next()).order().number();
		sender.sendDue();
		var luck = random.nextInt(100);
		if (luck < 70) {
			later(minutes(2, 235), () -> customerAnswers(number));
		}
		else if (luck < 80) {
			later(minutes(305, 1200), () -> customerAnswers(number));
		}
		else {
			later(minutes(1560, 4320), () -> shopCalls(number));
		}
	}

	private void customerAnswers(String number) {
		var token = phone.messages(number).getLast().token();
		if (happens(12)) {
			service.cancelByCustomer(token);
			return;
		}
		if (happens(6)) {
			service.correctAddress(token, orders.correction());
		}
		service.confirmByCustomer(token);
		later(minutes(240, 1200), () -> ship(number));
	}

	private void shopCalls(String number) {
		if (happens(40)) {
			service.cancelByShop(number, "Não atendeu às ligações");
			return;
		}
		service.confirmByShop(number, "Confirmou por telefone");
		later(minutes(240, 1200), () -> ship(number));
	}

	private void ship(String number) {
		service.release(number);
		later(minutes(2880, 8640), () -> finish(number));
	}

	private void finish(String number) {
		var luck = random.nextInt(100);
		if (luck < 91) {
			service.recordResult(number, OrderStatus.ENTREGUE, null);
			return;
		}
		var reason = luck < 96 ? ReturnReason.RECUSA : luck < 99 ? ReturnReason.AUSENCIA : ReturnReason.ENDERECO;
		service.recordResult(number, OrderStatus.DEVOLVIDO, reason);
	}

	private boolean happens(int percent) {
		return random.nextInt(100) < percent;
	}

	private Duration minutes(int from, int to) {
		return Duration.ofMinutes(random.nextInt(from, to));
	}

	private void later(Duration delay, Runnable action) {
		at(clock.instant().plus(delay), action);
	}

	private void at(Instant at, Runnable action) {
		steps.add(new Step(at, sequence++, action));
	}

}
