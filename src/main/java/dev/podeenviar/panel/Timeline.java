package dev.podeenviar.panel;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import dev.podeenviar.order.OrderView;
import dev.podeenviar.panel.PanelQueries.SentMessage;

record Timeline(List<Entry> entries) {

	record Entry(Instant at, String title, String author, String detail) {

	}

	static Timeline of(OrderView order, List<SentMessage> messages) {
		var changes = order.history().stream().map(Timeline::entry);
		var sent = messages.stream()
			.map(message -> new Entry(message.sentAt(), "message." + message.type(), "author.MENSAGEM", null));
		return new Timeline(Stream.concat(changes, sent).sorted(Comparator.comparing(Entry::at)).toList());
	}

	private static Entry entry(OrderView.Change change) {
		var author = "author." + change.actor();
		if (change.from() == change.to()) {
			return new Entry(change.at(), "history.ENDERECO", author, null);
		}
		return new Entry(change.at(), "history." + change.to(), author, change.detail());
	}

}
