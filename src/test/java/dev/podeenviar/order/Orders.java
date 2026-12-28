package dev.podeenviar.order;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class Orders {

	private static final AtomicInteger NEXT = new AtomicInteger();

	private Orders() {
	}

	public static String number() {
		return "T-" + NEXT.incrementAndGet();
	}

	public static NewOrder order(String number) {
		return order(number, 15990L);
	}

	public static NewOrder order(String number, long totalCents) {
		return order(number, "Maria", totalCents);
	}

	public static NewOrder orderFrom(String number, String customerName) {
		return order(number, customerName, 15990L);
	}

	private static NewOrder order(String number, String customerName, long totalCents) {
		return new NewOrder(number, customerName, "00900000000", List.of(new OrderItem("Luminária de mesa", 1)), totalCents,
				2350L, 2350L,
				new Address("Rua das Flores", "100", null, "Centro", "00000-000", "Cidade Exemplo", "SC"));
	}

	public static AddressCorrection correction() {
		return new AddressCorrection("Rua das Palmeiras", "200", "Casa 2", "Centro", "00000-001");
	}

}
