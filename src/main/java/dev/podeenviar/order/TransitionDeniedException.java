package dev.podeenviar.order;

public class TransitionDeniedException extends RuntimeException {

	private final OrderStatus current;

	TransitionDeniedException(OrderStatus current) {
		super("order is " + current);
		this.current = current;
	}

	public OrderStatus current() {
		return current;
	}

}
