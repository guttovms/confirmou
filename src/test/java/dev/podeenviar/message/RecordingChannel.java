package dev.podeenviar.message;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.annotation.Primary;

@Primary
public class RecordingChannel implements Channel {

	private final List<Delivery> sent = new CopyOnWriteArrayList<>();

	private volatile boolean down;

	@Override
	public void send(Delivery delivery) {
		if (down) {
			throw new IllegalStateException("could not reach " + delivery.phone());
		}
		sent.add(delivery);
	}

	List<Delivery> sent() {
		return List.copyOf(sent);
	}

	public void goDown() {
		down = true;
	}

	public void reset() {
		down = false;
		sent.clear();
	}

}
