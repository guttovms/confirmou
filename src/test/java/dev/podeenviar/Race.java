package dev.podeenviar;

import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import dev.podeenviar.order.TransitionDeniedException;

public record Race<A, B>(Attempt<A> first, Attempt<B> second) {

	public record Attempt<T>(T value, TransitionDeniedException denied) {

		public boolean succeeded() {
			return denied == null;
		}

	}

	public static <A, B> Race<A, B> between(Callable<A> first, Callable<B> second) throws Exception {
		var start = new CyclicBarrier(2);
		try (var pool = Executors.newFixedThreadPool(2)) {
			var one = pool.submit(() -> attempt(start, first));
			var two = pool.submit(() -> attempt(start, second));
			return new Race<>(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS));
		}
	}

	public static Race<Object, Object> between(Runnable first, Runnable second) throws Exception {
		return between(Executors.callable(first), Executors.callable(second));
	}

	private static <T> Attempt<T> attempt(CyclicBarrier start, Callable<T> action) throws Exception {
		start.await(10, TimeUnit.SECONDS);
		try {
			return new Attempt<>(action.call(), null);
		}
		catch (TransitionDeniedException denied) {
			return new Attempt<>(null, denied);
		}
	}

}
