package dev.confirmou.order;

public class OrderNotFoundException extends RuntimeException {

	OrderNotFoundException() {
		super("order not found");
	}

}
