package dev.podeenviar;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FormatsTest {

	private static final Instant NOW = Instant.parse("2026-12-27T01:30:00Z");

	private final Formats format = new Formats(Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void writesMoneyInReais() {
		assertThat(format.money(15990)).isEqualTo("R$ 159,90");
		assertThat(format.money(123456789)).isEqualTo("R$ 1.234.567,89");
	}

	@Test
	void writesRatesAndAdmitsWhenThereIsNoData() {
		assertThat(format.percent(9, 98)).isEqualTo("9,2%");
		assertThat(format.percent(0, 98)).isEqualTo("0,0%");
		assertThat(format.percent(0, 0)).isEqualTo("sem dados");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "00900000000|(00) 90000-0000", "0030000000|(00) 3000-0000",
			"+5500900000000|+5500900000000" })
	void writesBrazilianPhones(String phone, String expected) {
		assertThat(format.phone(phone)).isEqualTo(expected);
	}

	@Test
	void writesMomentsInBrasiliaTime() {
		assertThat(format.moment(NOW)).isEqualTo("26/12/2026, 22:30");
	}

	@ParameterizedTest
	@CsvSource({ "PT59S,agora", "PT1M,há 1 min", "PT59M,há 59 min", "PT1H,há 1 h", "PT23H59M,há 23 h", "PT24H,há 1 dia",
			"PT72H,há 3 dias" })
	void writesHowLongAgo(Duration ago, String expected) {
		assertThat(format.since(NOW.minus(ago))).isEqualTo(expected);
	}

}
