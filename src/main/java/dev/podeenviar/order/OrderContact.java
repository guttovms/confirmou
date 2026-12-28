package dev.podeenviar.order;

public record OrderContact(Long id, String number, String customerName, String customerPhone, long totalCents,
		String token) {

}
