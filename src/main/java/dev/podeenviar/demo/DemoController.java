package dev.podeenviar.demo;

import java.time.Duration;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.podeenviar.StoreProperties;
import dev.podeenviar.deadline.DeadlineJob;
import dev.podeenviar.message.MessageSender;
import dev.podeenviar.order.OrderService;

@Controller
@Profile("demo")
@RequestMapping("/demo")
class DemoController {

	enum Step {

		HOURS(4), DAY(24);

		private final int hours;

		Step(int hours) {
			this.hours = hours;
		}

	}

	private final DemoPhone phone;

	private final DemoOrders orders;

	private final DemoClock clock;

	private final OrderService service;

	private final MessageSender sender;

	private final DeadlineJob deadlines;

	private final StoreProperties store;

	DemoController(DemoPhone phone, DemoOrders orders, DemoClock clock, OrderService service, MessageSender sender,
			DeadlineJob deadlines, StoreProperties store) {
		this.phone = phone;
		this.orders = orders;
		this.clock = clock;
		this.service = service;
		this.sender = sender;
		this.deadlines = deadlines;
		this.store = store;
	}

	@GetMapping
	String show(@RequestParam(required = false) String order, Model model) {
		var customers = phone.newestCustomers();
		var owner = order == null ? customers.getFirst()
				: phone.customer(order).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		model.addAttribute("store", store.name());
		model.addAttribute("customers", customers);
		model.addAttribute("owner", owner);
		model.addAttribute("messages", phone.messages(owner.number()));
		model.addAttribute("now", clock.instant());
		return "demo/phone";
	}

	@PostMapping("/orders")
	String placeOrder(RedirectAttributes redirect) {
		var number = service.create(orders.next()).order().number();
		sender.sendDue();
		return backTo(number, redirect);
	}

	@PostMapping("/clock")
	String advance(@RequestParam Step step, @RequestParam String order, RedirectAttributes redirect) {
		for (var hour = 0; hour < step.hours; hour++) {
			clock.advance(Duration.ofHours(1));
			deadlines.apply();
			sender.sendDue();
		}
		return backTo(order, redirect);
	}

	private String backTo(String order, RedirectAttributes redirect) {
		redirect.addAttribute("order", order);
		return "redirect:/demo";
	}

}
