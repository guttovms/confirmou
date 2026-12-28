package dev.naporta.order;

public class ContentConflictException extends RuntimeException {

	ContentConflictException(String number) {
		super("order " + number + " already exists with other content");
	}

}
