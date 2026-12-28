package dev.podeenviar.order;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_history")
class OrderEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	@Enumerated(EnumType.STRING)
	private OrderStatus fromStatus;

	@Enumerated(EnumType.STRING)
	private OrderStatus toStatus;

	@Enumerated(EnumType.STRING)
	private Actor actor;

	private String detail;

	private Instant happenedAt;

	protected OrderEvent() {
	}

	OrderEvent(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, Actor actor, String detail,
			Instant happenedAt) {
		this.orderId = orderId;
		this.fromStatus = fromStatus;
		this.toStatus = toStatus;
		this.actor = actor;
		this.detail = detail;
		this.happenedAt = happenedAt;
	}

	OrderView.Change toChange() {
		return new OrderView.Change(fromStatus, toStatus, actor, detail, happenedAt);
	}

}
