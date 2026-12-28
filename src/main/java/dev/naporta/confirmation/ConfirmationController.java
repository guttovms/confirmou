package dev.naporta.confirmation;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;

import dev.naporta.StoreProperties;
import dev.naporta.order.AddressCorrection;
import dev.naporta.order.OrderNotFoundException;
import dev.naporta.order.OrderService;

@Controller
@RequestMapping("/c/{token}")
class ConfirmationController {

	private static final String BACK_TO_ORDER = "redirect:/c/{token}";

	private final OrderService orders;

	private final StoreProperties store;

	ConfirmationController(OrderService orders, StoreProperties store) {
		this.orders = orders;
		this.store = store;
	}

	@ModelAttribute("store")
	String store() {
		return store.name();
	}

	@GetMapping
	String view(@PathVariable String token, Model model) {
		model.addAttribute("order", orders.viewForCustomer(token));
		return "confirmation/order";
	}

	@GetMapping("/cancel")
	String askToCancel(@PathVariable String token) {
		return orders.viewForCustomer(token).canChange() ? "confirmation/cancel" : BACK_TO_ORDER;
	}

	@GetMapping("/address")
	String askForAddress(@PathVariable String token, Model model) {
		var order = orders.viewForCustomer(token);
		if (!order.canChange()) {
			return BACK_TO_ORDER;
		}
		var address = order.address();
		model.addAttribute("order", order);
		model.addAttribute("form", new AddressCorrection(address.street(), address.streetNumber(),
				address.complement(), address.district(), address.postalCode()));
		return "confirmation/address";
	}

	@ExceptionHandler(OrderNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	String notFound(Model model) {
		model.addAttribute("status", 404);
		return "error";
	}

}
