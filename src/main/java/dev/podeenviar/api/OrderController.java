package dev.podeenviar.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.podeenviar.order.NewOrder;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderView;
import dev.podeenviar.order.ReleasedOrder;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
class OrderController {

	private final OrderService service;

	OrderController(OrderService service) {
		this.service = service;
	}

	@PostMapping
	ResponseEntity<OrderView> create(@Valid @RequestBody NewOrder request) {
		var result = service.create(request);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.order());
	}

	@GetMapping("/{number}")
	OrderView view(@PathVariable String number) {
		return service.view(number);
	}

	@PostMapping("/{number}/release")
	ReleasedOrder release(@PathVariable String number) {
		return service.release(number);
	}

	@PostMapping("/{number}/decision")
	OrderView decide(@PathVariable String number, @Valid @RequestBody DecisionRequest request) {
		return switch (request.decision()) {
			case CONFIRMAR -> service.confirmByShop(number, request.reason());
			case CANCELAR -> service.cancelByShop(number, request.reason());
		};
	}

	@PostMapping("/{number}/result")
	OrderView recordResult(@PathVariable String number, @Valid @RequestBody ResultRequest request) {
		return service.recordResult(number, request.result().status, request.reason());
	}

}
