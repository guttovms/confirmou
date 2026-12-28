package dev.podeenviar.order;

import java.time.Instant;
import java.util.List;

public record OrderView(String number, OrderStatus status, ReturnReason returnReason, String customerName,
		String customerPhone, List<OrderItem> items, long totalCents, long freightOutCents, long freightReturnCents,
		Address address, Instant createdAt, Instant statusSince, List<Change> history) {

	public record Change(OrderStatus from, OrderStatus to, Actor actor, String detail, Instant at) {

	}

}
