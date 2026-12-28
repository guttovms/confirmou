package dev.podeenviar.order;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderEventRepository extends JpaRepository<OrderEvent, Long> {

	List<OrderEvent> findByOrderIdOrderById(Long orderId);

}
