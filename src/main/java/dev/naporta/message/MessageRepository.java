package dev.naporta.message;

import java.time.Instant;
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

}
