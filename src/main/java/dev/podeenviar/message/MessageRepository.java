package dev.podeenviar.message;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.NativeQuery;

import jakarta.persistence.LockModeType;

interface MessageRepository extends JpaRepository<Message, Long> {

	@NativeQuery("""
			select * from messages
			where status = 'PENDENTE' and next_attempt_at <= :now
			order by next_attempt_at, id
			limit 1
			for update skip locked""")
	Optional<Message> lockNextDue(Instant now);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Message> findForChangeById(Long id);

	boolean existsByOrderIdAndType(Long orderId, MessageType type);

	@NativeQuery("""
			select m.order_id from messages m join orders o on o.id = m.order_id
			where m.type = 'CONFIRMACAO' and m.sent_at <= :limit and o.status = 'AGUARDANDO'
			order by m.sent_at""")
	List<Long> findUnansweredSince(Instant limit);

	@NativeQuery("""
			select m.order_id from messages m join orders o on o.id = m.order_id
			where m.type = 'CONFIRMACAO' and m.sent_at <= :limit and o.status = 'AGUARDANDO'
			and not exists (select 1 from messages r where r.order_id = m.order_id and r.type = 'LEMBRETE')
			order by m.sent_at""")
	List<Long> findUnremindedSince(Instant limit);

}
