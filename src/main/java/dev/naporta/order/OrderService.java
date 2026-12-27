package dev.naporta.order;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.databind.json.JsonMapper;

@Service
public class OrderService {

	private final OrderRepository orders;

	private final OrderEventRepository events;

	private final TransactionTemplate transactions;

	private final JsonMapper json;

	private final Clock clock;

	private final SecureRandom random = new SecureRandom();

	OrderService(OrderRepository orders, OrderEventRepository events, TransactionTemplate transactions, JsonMapper json,
			Clock clock) {
		this.orders = orders;
		this.events = events;
		this.transactions = transactions;
		this.json = json;
		this.clock = clock;
	}

	public CreateResult create(NewOrder request) {
		var hash = hash(request);
		try {
			return transactions.execute(tx -> existing(request.number(), hash).orElseGet(() -> insert(request, hash)));
		}
		catch (DataIntegrityViolationException conflict) {
			return transactions.execute(tx -> existing(request.number(), hash).orElseThrow(() -> conflict));
		}
	}

	@Transactional(readOnly = true)
	public OrderView view(String number) {
		return toView(orders.findByNumber(number).orElseThrow(OrderNotFoundException::new));
	}

	private Optional<CreateResult> existing(String number, String hash) {
		return orders.findByNumber(number).map(order -> {
			if (!order.contentHash().equals(hash)) {
				throw new ContentConflictException(number);
			}
			return new CreateResult(toView(order), false);
		});
	}

	private CreateResult insert(NewOrder request, String hash) {
		var now = clock.instant();
		var order = orders.saveAndFlush(new StoreOrder(request, hash, randomToken(), now));
		events.save(new OrderEvent(order.id(), null, order.status(), Actor.LOJA, null, now));
		return new CreateResult(toView(order), true);
	}

	private OrderView toView(StoreOrder order) {
		var history = events.findByOrderIdOrderById(order.id()).stream().map(OrderEvent::toChange).toList();
		return new OrderView(order.number(), order.status(), order.returnReason(), order.customerName(),
				order.customerPhone(), order.items(), order.totalCents(), order.freightOutCents(),
				order.freightReturnCents(), order.address(), order.createdAt(), order.statusSince(), history);
	}

	private String randomToken() {
		var bytes = new byte[32];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private String hash(NewOrder request) {
		try {
			var digest = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(request));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException(impossible);
		}
	}

}
