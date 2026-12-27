package dev.naporta.order;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderRepository extends JpaRepository<StoreOrder, Long> {

	Optional<StoreOrder> findByNumber(String number);

	Optional<StoreOrder> findForChangeByNumber(String number);

	Optional<StoreOrder> findForChangeByToken(String token);

}
