package dev.podeenviar.order;

public class OrderNotFoundException extends RuntimeException {

	OrderNotFoundException() {
		super("order not found");
	}

}
