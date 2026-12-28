package dev.podeenviar.panel;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.ReturnReason;

@Component
class PanelQueries {

	static final int PAGE_SIZE = 50;

	record Row(String number, String customerName, String firstItem, int items, long totalCents, OrderStatus status,
			ReturnReason returnReason, String detail, Instant statusSince) {

	}

	record Page(List<Row> rows, int number, boolean hasMore) {

	}

	record Numbers(long finished, long returned, long refused, long lostFreightCents, long avoidedFreightCents) {

	}

	record SentMessage(String type, Instant sentAt) {

	}

	private record StatusCount(OrderStatus status, long total) {

	}

	private final JdbcClient jdbc;

	PanelQueries(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Map<OrderStatus, Long> countByStatus() {
		return jdbc.sql("select status, count(*) as total from orders group by status")
			.query(StatusCount.class)
			.list()
			.stream()
			.collect(Collectors.toMap(StatusCount::status, StatusCount::total));
	}

	Page page(OrderList list, int number) {
		var rows = jdbc.sql("""
				select o.number, o.customer_name, o.total_cents, o.status, o.return_reason, o.status_since,
					(select i.description from order_items i where i.order_id = o.id and i.line = 0) as first_item,
					(select count(*) from order_items i where i.order_id = o.id) as items,
					(select h.detail from order_history h
						where h.order_id = o.id and h.to_status = o.status and h.from_status <> h.to_status
						order by h.id desc limit 1) as detail
				from orders o
				where o.status in (:statuses)
				order by o.status_since desc, o.id desc
				limit :limit offset :offset""")
			.param("statuses", list.statuses.stream().map(Enum::name).toList())
			.param("limit", PAGE_SIZE + 1)
			.param("offset", (long) number * PAGE_SIZE)
			.query(Row.class)
			.list();
		return new Page(rows.stream().limit(PAGE_SIZE).toList(), number, rows.size() > PAGE_SIZE);
	}

	List<SentMessage> sentMessages(String number) {
		return jdbc.sql("""
				select m.type, m.sent_at from messages m join orders o on o.id = m.order_id
				where o.number = :number and m.status = 'ENVIADA'
				order by m.sent_at""").param("number", number).query(SentMessage.class).list();
	}

	Numbers numbers() {
		return jdbc.sql("""
				select
					count(*) filter (where o.status in ('ENTREGUE', 'DEVOLVIDO')) as finished,
					count(*) filter (where o.status = 'DEVOLVIDO') as returned,
					count(*) filter (where o.return_reason = 'RECUSA') as refused,
					coalesce(sum(o.freight_out_cents + o.freight_return_cents)
						filter (where o.status = 'DEVOLVIDO'), 0) as lost_freight_cents,
					coalesce(sum(o.freight_out_cents + o.freight_return_cents)
						filter (where exists (select 1 from order_history h
							where h.order_id = o.id and h.to_status = 'CANCELADO' and h.actor = 'CLIENTE')), 0)
						as avoided_freight_cents
				from orders o""").query(Numbers.class).single();
	}

}
