package dev.podeenviar.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class DemoHistoryTest extends DemoTest {

	@Autowired
	private DemoHistory history;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void isTheSameEveryTime() {
		assertThat(totals("select status, count(*) from orders group by status"))
			.isEqualTo(Map.of("SEM_RESPOSTA", 4L, "AGUARDANDO", 14L, "CONFIRMADO", 15L, "LIBERADO", 112L, "ENTREGUE", 620L,
					"DEVOLVIDO", 49L, "CANCELADO", 186L));
		assertThat(totals("select return_reason, count(*) from orders where return_reason is not null group by return_reason"))
			.isEqualTo(Map.of("RECUSA", 26L, "AUSENCIA", 16L, "ENDERECO", 7L));
	}

	@Test
	void followsTheRulesOfTheRealSystem() {
		assertThat(count("select count(*) from orders o where not exists (select 1 from messages m"
				+ " where m.order_id = o.id and m.type = 'CONFIRMACAO' and m.status = 'ENVIADA')")).isZero();
		assertThat(count("select count(*) from order_history l where l.to_status = 'LIBERADO'"
				+ " and l.from_status <> 'CONFIRMADO'")).isZero();
		assertThat(count("select count(*) from orders o where o.status <> (select h.to_status from order_history h"
				+ " where h.order_id = o.id order by h.id desc limit 1)")).isZero();
	}

	@Test
	void fillsTheLastThirtyDaysAndNothingAfterNow() {
		assertThat(count("select count(*) from orders where created_at < now() - interval '30 days 5 minutes'")).isZero();
		assertThat(count("select count(*) from order_history where happened_at > now()")).isZero();
		assertThat(count("select count(distinct created_at::date) from orders")).isGreaterThanOrEqualTo(30);
	}

	@Test
	void refusesADatabaseThatAlreadyHasOrders() {
		assertThatIllegalStateException().isThrownBy(history::afterSingletonsInstantiated)
			.withMessageContaining("banco vazio");
	}

	private long count(String sql) {
		return jdbc.sql(sql).query(Long.class).single();
	}

	private Map<String, Long> totals(String sql) {
		return jdbc.sql(sql)
			.query((row, line) -> Map.entry(row.getString(1), row.getLong(2)))
			.list()
			.stream()
			.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

}
