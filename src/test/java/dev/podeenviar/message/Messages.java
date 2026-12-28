package dev.podeenviar.message;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;

public record Messages(JdbcClient jdbc) {

	public record Row(String type, String status, int attempts, String text) {

		public String token() {
			return text.substring(text.lastIndexOf('/') + 1);
		}

	}

	public List<Row> of(String orderNumber) {
		return jdbc.sql("""
				select m.type, m.status, m.attempts, m.text
				from messages m join orders o on o.id = m.order_id
				where o.number = ? order by m.id""").param(orderNumber).query(Row.class).list();
	}

	public void clear() {
		jdbc.sql("truncate orders cascade").update();
	}

}
