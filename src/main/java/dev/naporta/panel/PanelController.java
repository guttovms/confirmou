package dev.naporta.panel;

import java.util.Arrays;
import java.util.List;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.naporta.order.Actor;
import dev.naporta.order.OrderNotFoundException;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.TransitionDeniedException;
import dev.naporta.order.Transitions;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/panel/orders")
class PanelController {

	record MenuItem(String slug, String title, String icon, long total, boolean current, boolean attention) {

	}

	private final PanelQueries queries;

	private final OrderService orders;

	PanelController(PanelQueries queries, OrderService orders) {
		this.queries = queries;
		this.orders = orders;
	}

	@InitBinder("form")
	void trim(WebDataBinder binder) {
		binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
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
		model.addAttribute("form", new DecisionForm(null, null));
		return show(number, model);
	}

	@PostMapping("/{number}/decision")
	String decide(@PathVariable String number, @Valid @ModelAttribute("form") DecisionForm form,
			BindingResult problems, Model model, RedirectAttributes redirect, HttpServletResponse response) {
		if (problems.hasErrors()) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			return show(number, model);
		}
		try {
			switch (form.decision()) {
				case CONFIRMAR -> orders.confirmByShop(number, form.reason());
				case CANCELAR -> orders.cancelByShop(number, form.reason());
			}
		}
		catch (TransitionDeniedException denied) {
			redirect.addFlashAttribute("denied", true);
		}
		return "redirect:/panel/orders/{number}";
	}

	@ExceptionHandler(OrderNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	String notFound(Model model) {
		model.addAttribute("status", 404);
		return "error";
	}

	private String show(String number, Model model) {
		var order = orders.view(number);
		model.addAttribute("menu", menu(OrderList.containing(order.status())));
		model.addAttribute("order", order);
		model.addAttribute("timeline", Timeline.of(order, queries.sentMessages(number)).entries());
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
