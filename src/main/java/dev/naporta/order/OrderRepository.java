package dev.naporta.order;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderRepository extends JpaRepository<StoreOrder, Long> {

	Optional<StoreOrder> findByNumber(String number);

}
