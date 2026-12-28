package dev.podeenviar.demo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.podeenviar.order.OrderStatus;

@Component
@Profile("demo")
class DemoPhone {

	record Message(String text, Instant sentAt) {

		public String body() {
			return text.substring(0, text.lastIndexOf(' '));
		}

		public String link() {
			return text.substring(text.lastIndexOf(' ') + 1);
		}

		String token() {
			return text.substring(text.lastIndexOf('/') + 1);
		}

	}

	record Customer(String number, String customerName, String customerPhone, OrderStatus status) {

	}

	private final JdbcClient jdbc;

	DemoPhone(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	List<Customer> newestCustomers() {
		return jdbc.sql("select number, customer_name, customer_phone, status from orders order by id desc limit 6")
			.query(Customer.class)
			.list();
	}

	Optional<Customer> customer(String number) {
		return jdbc.sql("select number, customer_name, customer_phone, status from orders where number = :number")
			.param("number", number)
			.query(Customer.class)
			.optional();
	}

	List<Message> messages(String number) {
		return jdbc.sql("""
				select m.text, m.sent_at from messages m join orders o on o.id = m.order_id
				where o.number = :number and m.status = 'ENVIADA'
				order by m.sent_at""").param("number", number).query(Message.class).list();
	}

}
