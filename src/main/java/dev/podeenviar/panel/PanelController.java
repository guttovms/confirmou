package dev.podeenviar.panel;

import java.util.Arrays;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.podeenviar.order.Actor;
import dev.podeenviar.order.OrderNotFoundException;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.OrderView;
import dev.podeenviar.order.TransitionDeniedException;
import dev.podeenviar.order.Transitions;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/panel/orders")
class PanelController {

	record MenuItem(String slug, String title, String icon, long total, boolean current, boolean attention) {

	}

	private static final String BACK_TO_ORDER = "redirect:/panel/orders/{number}";

	private final PanelQueries queries;

	private final OrderService orders;

	PanelController(PanelQueries queries, OrderService orders) {
		this.queries = queries;
		this.orders = orders;
	}

	@GetMapping
	String list(@RequestParam(defaultValue = "") String list, @RequestParam(defaultValue = "0") int page,
			Model model) {
		var current = OrderList.named(list);
		model.addAttribute("menu", menu(current));
		model.addAttribute("slug", current.slug);
		model.addAttribute("title", current.title);
		model.addAttribute("numbers", queries.numbers());
		model.addAttribute("page", queries.page(current, Math.max(page, 0)));
		return "panel/orders";
	}

	@GetMapping("/{number}")
	String view(@PathVariable String number, Model model) {
		model.addAttribute("form", new DecisionForm(null, null, null));
		return show(orders.view(number), model);
	}

	@GetMapping("/{number}/decision")
	String reopen() {
		return BACK_TO_ORDER;
	}

	@PostMapping("/{number}/decision")
	String decide(@PathVariable String number, @Valid @ModelAttribute("form") DecisionForm form,
			BindingResult problems, Model model, RedirectAttributes redirect, HttpServletResponse response) {
		if (problems.hasErrors()) {
			var order = orders.view(number);
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			model.addAttribute("denied", order.status().changedSince(form.seen()));
			return show(order, model);
		}
		try {
			switch (form.decision()) {
				case CONFIRMAR -> orders.confirmByShop(number, form.reason(), form.seen());
				case CANCELAR -> orders.cancelByShop(number, form.reason(), form.seen());
			}
		}
		catch (TransitionDeniedException denied) {
			redirect.addFlashAttribute("denied", true);
		}
		return BACK_TO_ORDER;
	}

	@ExceptionHandler(OrderNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	String notFound(Model model) {
		model.addAttribute("status", 404);
		return "error";
	}

	private String show(OrderView order, Model model) {
		model.addAttribute("menu", menu(OrderList.containing(order.status())));
		model.addAttribute("order", order);
		model.addAttribute("timeline", Timeline.of(order, queries.sentMessages(order.number())).entries());
		model.addAttribute("canConfirm", Transitions.allowed(order.status(), OrderStatus.CONFIRMADO, Actor.LOJA));
		model.addAttribute("canCancel", Transitions.allowed(order.status(), OrderStatus.CANCELADO, Actor.LOJA));
		return "panel/order";
	}

	private List<MenuItem> menu(OrderList current) {
		var totals = queries.countByStatus();
		return Arrays.stream(OrderList.values()).map(list -> {
			var total = list.statuses.stream().mapToLong(status -> totals.getOrDefault(status, 0L)).sum();
			return new MenuItem(list.slug, list.title, list.icon, total, list == current,
					list == OrderList.UNANSWERED && total > 0);
		}).toList();
	}

}
