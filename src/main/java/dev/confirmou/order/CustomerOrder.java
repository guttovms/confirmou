package dev.confirmou.order;

import java.util.List;

public record CustomerOrder(String customerName, List<OrderItem> items, long totalCents, OrderStatus status,
		Address address) {

	public boolean canChange() {
		return address != null;
	}

}
