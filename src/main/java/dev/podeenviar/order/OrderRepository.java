package dev.podeenviar.order;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

interface OrderRepository extends JpaRepository<StoreOrder, Long> {

	Optional<StoreOrder> findByNumber(String number);

	Optional<StoreOrder> findByToken(String token);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<StoreOrder> findForChangeById(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<StoreOrder> findForChangeByNumber(String number);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<StoreOrder> findForChangeByToken(String token);

}
