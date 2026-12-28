package dev.podeenviar.confirmation;

import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;

import dev.podeenviar.StoreProperties;
import dev.podeenviar.order.AddressCorrection;
import dev.podeenviar.order.OrderNotFoundException;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.TransitionDeniedException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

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

	@InitBinder("form")
	void trim(WebDataBinder binder) {
		binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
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

	@GetMapping("/confirm")
	String reopen() {
		return BACK_TO_ORDER;
	}

	@PostMapping("/confirm")
	String confirm(@PathVariable String token, Model model, HttpServletResponse response) {
		return change(() -> orders.confirmByCustomer(token), token, model, response);
	}

	@PostMapping("/cancel")
	String cancel(@PathVariable String token, Model model, HttpServletResponse response) {
		return change(() -> orders.cancelByCustomer(token), token, model, response);
	}

	@PostMapping("/address")
	String correctAddress(@PathVariable String token, @Valid @ModelAttribute("form") AddressCorrection form,
			BindingResult problems, Model model, HttpServletResponse response) {
		if (!problems.hasErrors()) {
			return change(() -> orders.correctAddress(token, form), token, model, response);
		}
		var order = orders.viewForCustomer(token);
		if (!order.canChange()) {
			return BACK_TO_ORDER;
		}
		response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
		model.addAttribute("order", order);
		return "confirmation/address";
	}

	private String change(Runnable action, String token, Model model, HttpServletResponse response) {
		try {
			action.run();
			return BACK_TO_ORDER;
		}
		catch (TransitionDeniedException denied) {
			response.setStatus(HttpServletResponse.SC_CONFLICT);
			model.addAttribute("denied", true);
			return view(token, model);
		}
	}

	@ExceptionHandler(OrderNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	String notFound(Model model) {
		model.addAttribute("status", 404);
		return "error";
	}

}
