package dev.podeenviar;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

@Component("format")
public class Formats {

	private static final Locale BRAZIL = Locale.of("pt", "BR");

	private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm")
		.withZone(ZoneId.of("America/Sao_Paulo"));

	private final Clock clock;

	Formats(Clock clock) {
		this.clock = clock;
	}

	public String money(long cents) {
		return NumberFormat.getCurrencyInstance(BRAZIL).format(BigDecimal.valueOf(cents, 2)).replace('\u00a0', ' ');
	}

	public String percent(long part, long whole) {
		return whole == 0 ? "sem dados" : String.format(BRAZIL, "%.1f%%", 100.0 * part / whole);
	}

	public String phone(String phone) {
		return switch (phone.length()) {
			case 10 -> phone.replaceFirst("(\\d{2})(\\d{4})(\\d{4})", "($1) $2-$3");
			case 11 -> phone.replaceFirst("(\\d{2})(\\d{5})(\\d{4})", "($1) $2-$3");
			default -> phone;
		};
	}

	public String moment(Instant at) {
		return MOMENT.format(at);
	}

	public String since(Instant at) {
		var ago = Duration.between(at, clock.instant());
		if (ago.toMinutes() < 1) {
			return "agora";
		}
		if (ago.toHours() < 1) {
			return "há %d min".formatted(ago.toMinutes());
		}
		if (ago.toDays() < 1) {
			return "há %d h".formatted(ago.toHours());
		}
		return ago.toDays() == 1 ? "há 1 dia" : "há %d dias".formatted(ago.toDays());
	}

}
