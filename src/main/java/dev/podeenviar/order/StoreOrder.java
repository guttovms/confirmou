package dev.podeenviar.order;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
class StoreOrder {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String number;

	private String contentHash;

	private String token;

	private String customerName;

	private String customerPhone;

	@ElementCollection
	@CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
	@OrderColumn(name = "line")
	private List<OrderItem> items = new ArrayList<>();

	private long totalCents;

	private long freightOutCents;

	private long freightReturnCents;

	@Embedded
	private Address address;

	@Enumerated(EnumType.STRING)
	private OrderStatus status;

	@Enumerated(EnumType.STRING)
	private ReturnReason returnReason;

	private Instant createdAt;

	private Instant statusSince;

	protected StoreOrder() {
	}

	StoreOrder(NewOrder request, String contentHash, String token, Instant now) {
		this.number = request.number();
		this.contentHash = contentHash;
		this.token = token;
		this.customerName = request.customerName();
		this.customerPhone = request.customerPhone();
		this.items.addAll(request.items());
		this.totalCents = request.totalCents();
		this.freightOutCents = request.freightOutCents();
		this.freightReturnCents = request.freightReturnCents();
		this.address = request.address();
		this.status = OrderStatus.AGUARDANDO;
		this.createdAt = now;
		this.statusSince = now;
	}

	void changeStatus(OrderStatus status, ReturnReason returnReason, Instant now) {
		this.status = status;
		this.returnReason = returnReason;
		this.statusSince = now;
	}

	void changeAddress(Address address) {
		this.address = address;
	}

	Long id() {
		return id;
	}

	String number() {
		return number;
	}

	String contentHash() {
		return contentHash;
	}

	String token() {
		return token;
	}

	String customerName() {
		return customerName;
	}

	String customerPhone() {
		return customerPhone;
	}

	List<OrderItem> items() {
		return List.copyOf(items);
	}

	long totalCents() {
		return totalCents;
	}

	long freightOutCents() {
		return freightOutCents;
	}

	long freightReturnCents() {
		return freightReturnCents;
	}

	Address address() {
		return address;
	}

	OrderStatus status() {
		return status;
	}

	ReturnReason returnReason() {
		return returnReason;
	}

	Instant createdAt() {
		return createdAt;
	}

	Instant statusSince() {
		return statusSince;
	}

}
