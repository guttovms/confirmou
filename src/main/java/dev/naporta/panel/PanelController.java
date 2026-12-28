package dev.naporta.panel;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/panel/orders")
class PanelController {

	record MenuItem(String slug, String title, String icon, long total, boolean current, boolean attention) {

	}

	private final PanelQueries queries;

	PanelController(PanelQueries queries) {
		this.queries = queries;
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

	private List<MenuItem> menu(OrderList current) {
		var totals = queries.countByStatus();
		return Arrays.stream(OrderList.values()).map(list -> {
			var total = list.statuses.stream().mapToLong(status -> totals.getOrDefault(status, 0L)).sum();
			return new MenuItem(list.slug, list.title, list.icon, total, list == current,
					list == OrderList.UNANSWERED && total > 0);
		}).toList();
	}

}
