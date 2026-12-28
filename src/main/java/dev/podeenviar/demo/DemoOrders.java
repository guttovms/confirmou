package dev.podeenviar.demo;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import dev.podeenviar.order.Address;
import dev.podeenviar.order.AddressCorrection;
import dev.podeenviar.order.NewOrder;
import dev.podeenviar.order.OrderItem;

@Component
@Profile("demo")
class DemoOrders {

	private record Product(String name, long cents) {

	}

	private static final List<String> NAMES = List.of("Maria", "João", "Tereza", "Caio", "Lívia", "Rafael", "Beatriz",
			"Otávio", "Helena", "Murilo", "Sônia", "Davi", "Clara", "Renato", "Iara", "Tomás", "Alice", "Jorge");

	private static final List<Product> PRODUCTS = List.of(new Product("Luminária de mesa", 8990),
			new Product("Jogo de panelas, 5 peças", 24990), new Product("Ventilador de coluna", 18990),
			new Product("Mochila escolar", 12990), new Product("Cafeteira", 15990), new Product("Tapete de sala", 13990),
			new Product("Fone de ouvido", 7990), new Product("Relógio de parede", 5990),
			new Product("Kit de ferramentas", 16990), new Product("Edredom de casal", 19990));

	private static final List<String> STREETS = List.of("Rua das Flores", "Rua das Palmeiras", "Rua do Mercado",
			"Avenida Central", "Travessa do Sol", "Rua da Fonte");

	private final Random random = new Random(2026);

	private int number = 1000;

	synchronized NewOrder next() {
		number++;
		var items = new ArrayList<OrderItem>();
		var total = 0L;
		for (var line = random.nextInt(10) < 7 ? 1 : 2; line > 0; line--) {
			var product = pick(PRODUCTS);
			var quantity = random.nextInt(10) < 8 ? 1 : 2;
			items.add(new OrderItem(product.name(), quantity));
			total += product.cents() * quantity;
		}
		var freight = 1890L + 100 * random.nextInt(15);
		return new NewOrder(String.valueOf(number), pick(NAMES), "0090000%04d".formatted(number), items, total, freight,
				freight, new Address(pick(STREETS), String.valueOf(10 + random.nextInt(900)), null, "Centro", "00000-000",
						"Cidade Exemplo", "SC"));
	}

	AddressCorrection correction() {
		return new AddressCorrection("Rua da Praça", "25", "Casa 2", "Centro", "00000-001");
	}

	private <T> T pick(List<T> options) {
		return options.get(random.nextInt(options.size()));
	}

}
