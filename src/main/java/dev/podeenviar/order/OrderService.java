package dev.podeenviar.order;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.databind.json.JsonMapper;

@Service
public class OrderService {

	private final OrderRepository orders;

	private final OrderEventRepository events;

	private final ApplicationEventPublisher publisher;

	private final TransactionTemplate transactions;

	private final JsonMapper json;

	private final Clock clock;

	private final SecureRandom random = new SecureRandom();

	OrderService(OrderRepository orders, OrderEventRepository events, ApplicationEventPublisher publisher,
			TransactionTemplate transactions, JsonMapper json, Clock clock) {
		this.orders = orders;
		this.events = events;
		this.publisher = publisher;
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

	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public OrderView view(String number) {
		return toView(orders.findByNumber(number).orElseThrow(OrderNotFoundException::new));
	}

	@Transactional(readOnly = true)
	public CustomerOrder viewForCustomer(String token) {
		var order = orders.findByToken(token).orElseThrow(OrderNotFoundException::new);
		var address = Transitions.acceptsAddressCorrection(order.status()) ? order.address() : null;
		return new CustomerOrder(order.customerName(), order.items(), order.totalCents(), order.status(), address);
	}

	@Transactional
	public void confirmByCustomer(String token) {
		change(byToken(token), OrderStatus.CONFIRMADO, null, Actor.CLIENTE, null);
	}

	@Transactional
	public void cancelByCustomer(String token) {
		change(byToken(token), OrderStatus.CANCELADO, null, Actor.CLIENTE, null);
	}

	@Transactional
	public void correctAddress(String token, AddressCorrection correction) {
		var order = byToken(token);
		if (!Transitions.acceptsAddressCorrection(order.status())) {
			throw new TransitionDeniedException(order.status());
		}
		var address = order.address().corrected(correction);
		if (address.equals(order.address())) {
			return;
		}
		order.changeAddress(address);
		events.save(new OrderEvent(order.id(), order.status(), order.status(), Actor.CLIENTE, "Endereço corrigido",
				clock.instant()));
	}

	@Transactional
	public OrderView confirmByShop(String number, String reason) {
		return toView(change(byNumber(number), OrderStatus.CONFIRMADO, null, Actor.LOJA, reason));
	}

	@Transactional
	public OrderView cancelByShop(String number, String reason) {
		return toView(change(byNumber(number), OrderStatus.CANCELADO, null, Actor.LOJA, reason));
	}

	@Transactional
	public void confirmByShop(String number, String reason, OrderStatus seen) {
		changeAsSeen(number, seen, OrderStatus.CONFIRMADO, reason);
	}

	@Transactional
	public void cancelByShop(String number, String reason, OrderStatus seen) {
		changeAsSeen(number, seen, OrderStatus.CANCELADO, reason);
	}

	@Transactional
	public ReleasedOrder release(String number) {
		var order = change(byNumber(number), OrderStatus.LIBERADO, null, Actor.LOJA, null);
		return new ReleasedOrder(order.number(), order.status(), order.address());
	}

	@Transactional
	public OrderView recordResult(String number, OrderStatus result, ReturnReason reason) {
		return toView(change(byNumber(number), result, reason, Actor.LOJA, null));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public Optional<OrderContact> lockWaiting(Long id) {
		return orders.findForChangeById(id).filter(OrderService::isWaiting).map(this::toContact);
	}

	@Transactional
	public void expire(Long id, String reason) {
		orders.findForChangeById(id)
			.filter(OrderService::isWaiting)
			.ifPresent(order -> change(order, OrderStatus.SEM_RESPOSTA, null, Actor.RELOGIO, reason));
	}

	private static boolean isWaiting(StoreOrder order) {
		return order.status() == OrderStatus.AGUARDANDO;
	}

	private StoreOrder byNumber(String number) {
		return orders.findForChangeByNumber(number).orElseThrow(OrderNotFoundException::new);
	}

	private StoreOrder byToken(String token) {
		return orders.findForChangeByToken(token).orElseThrow(OrderNotFoundException::new);
	}

	private void changeAsSeen(String number, OrderStatus seen, OrderStatus to, String reason) {
		var order = byNumber(number);
		if (order.status().changedSince(seen) && order.status() != to) {
			throw new TransitionDeniedException(order.status());
		}
		change(order, to, null, Actor.LOJA, reason);
	}

	private StoreOrder change(StoreOrder order, OrderStatus to, ReturnReason reason, Actor actor, String detail) {
		if (order.status() == to && order.returnReason() == reason) {
			return order;
		}
		if (!Transitions.allowed(order.status(), to, actor)) {
			throw new TransitionDeniedException(order.status());
		}
		var now = clock.instant();
		events.save(new OrderEvent(order.id(), order.status(), to, actor, detail, now));
		order.changeStatus(to, reason, now);
		return order;
	}

	private Optional<CreateResult> existing(String number, String hash) {
		return orders.findForChangeByNumber(number).map(order -> {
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
		publisher.publishEvent(new OrderCreated(toContact(order)));
		return new CreateResult(toView(order), true);
	}

	private OrderContact toContact(StoreOrder order) {
		return new OrderContact(order.id(), order.number(), order.customerName(), order.customerPhone(),
				order.totalCents(), order.token());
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
