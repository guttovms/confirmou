package dev.podeenviar.message;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "messages")
class Message {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	@Enumerated(EnumType.STRING)
	private MessageType type;

	private String text;

	@Enumerated(EnumType.STRING)
	private MessageStatus status;

	private int attempts;

	private Instant nextAttemptAt;

	private Instant createdAt;

	private Instant sentAt;

	protected Message() {
	}

	Message(Long orderId, MessageType type, String text, Instant now) {
		this.orderId = orderId;
		this.type = type;
		this.text = text;
		this.status = MessageStatus.PENDENTE;
		this.nextAttemptAt = now;
		this.createdAt = now;
	}

	void claimUntil(Instant leaseEnd) {
		this.attempts++;
		this.nextAttemptAt = leaseEnd;
	}

	void retryAt(Instant nextAttemptAt) {
		this.nextAttemptAt = nextAttemptAt;
	}

	void markSent(Instant now) {
		this.status = MessageStatus.ENVIADA;
		this.sentAt = now;
	}

	void markFailed() {
		this.status = MessageStatus.FALHOU;
	}

	void discard() {
		this.status = MessageStatus.DESCARTADA;
	}

	boolean isPending() {
		return status == MessageStatus.PENDENTE;
	}

	Long id() {
		return id;
	}

	Long orderId() {
		return orderId;
	}

	MessageType type() {
		return type;
	}

	String text() {
		return text;
	}

	int attempts() {
		return attempts;
	}

}
