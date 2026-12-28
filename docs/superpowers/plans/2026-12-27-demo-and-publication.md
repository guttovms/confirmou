# Pode Enviar, etapa 4: nome, demonstração e publicação. Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Objetivo:** qualquer pessoa clona o projeto, roda um comando e, em menos de um minuto depois de baixar tudo, faz o papel do cliente e da loja em um sistema com um mês de história. Depois disso, o projeto vai para o GitHub com um nome que não é de outra empresa.

**Arquitetura:** um perfil `demo` do Spring, com relógio móvel, banco próprio e uma tela a mais. O mês de história é simulado chamando o mesmo serviço de pedidos, a mesma fila e os mesmos prazos do sistema real. Nada é gravado direto no banco.

**Tecnologia:** a das etapas anteriores, sem biblioteca nova.

**Documento de origem:** `docs/superpowers/specs/2026-12-27-naporta-v1-design.md`

---

## Antes de começar

- Trabalhar na branch `feat/demo-and-readme`, criada a partir de `main`.
- **O código deste plano já rodou.** Ele foi escrito em um protótipo descartável, tarefa por tarefa, e copiado de lá por um script. Os resultados esperados são os que apareceram no protótipo.
- Antes de qualquer `./mvnw`: `colima start` e `source .local/env.sh` no mesmo terminal.
- Os blocos `diff` têm caminho e contexto completos e podem ser aplicados com `git apply`.
- **Suíte completa em duas partes.** As disputas de concorrência e o resto não dependem um do outro, então rodam ao mesmo tempo, em duas cópias da pasta:

```bash
rsync -a --delete --exclude target --exclude .git --exclude .env ./ /tmp/podeenviar-races/
(cd /tmp/podeenviar-races && caffeinate -i ./mvnw -B test -Dtest='OrderConcurrencyTest,ConcurrentJobsTest') &
caffeinate -i ./mvnw -B verify -Dtest='!OrderConcurrencyTest,!ConcurrentJobsTest'; wait
```

## O nome

O desenho mandava confirmar o nome antes de publicar. **"Na Porta" não serve:** a [naPorta](https://mundologistica.com.br/noticias/naporta-7-milhoes-entregas) é uma empresa brasileira de entregas, com mais de sete milhões de pacotes entregues. É o mesmo ramo.

Este plano usa **Pode Enviar**, porque é a resposta que a loja espera do sistema. Uma busca na web em 27/12/2026 não achou empresa nem aplicativo com esse nome. "Despacha" foi descartado por já ser um produto do mesmo ramo. A busca não substitui uma consulta de marca no INPI, que não foi feita.

O nome é decisão do Gustavo. Se ele preferir outro, o script da Tarefa 1 e os blocos seguintes mudam antes da execução.

## Decisões

- **O histórico passa pelas regras reais.** Gravar linhas prontas seria mais rápido, mas mostraria um banco que o sistema talvez nunca produzisse. Os 1.000 pedidos custam menos de 10 segundos.
- **Semente fixa.** O sorteio é sempre o mesmo, então o README cita números que qualquer pessoa vê iguais, e um teste os confere.
- **Banco próprio, na memória e recriado a cada início.** A demonstração nunca toca no banco de desenvolvimento. Se o programa for encerrado à força, o banco que sobrou é substituído na próxima vez.
- **Três proteções para a tela sem senha.** Ela mostra mensagens de clientes, então a rota só existe no perfil `demo`, o programa só atende o próprio computador, e o perfil se recusa a usar um banco que já tenha pedidos.
- **Senha da demonstração publicada de propósito.** Ela só abre dados inventados, no computador de quem rodou.
- **O CI executa o comando do README.** É a prova de que o projeto roda em outra máquina.
- **Publicar o histórico inteiro.** A varredura de 27/12/2026 não achou segredo, dado pessoal nem nome de empresa em nenhum commit, e todos usam o e-mail protegido do GitHub.
- **Primeiro privado, depois público.** O CI nunca rodou no GitHub. Se falhar, a correção acontece antes de alguém ver.

## Acréscimos ao desenho

- A tela do celular também faz um pedido novo e avança o relógio 4 horas ou 1 dia. Sem isso, o visitante só leria mensagens antigas.
- A tela mostra o usuário e a senha do painel da demonstração.

## Limites

- A demonstração usa proporções inventadas. Ela não prova que confirmar reduz recusas, e o README diz isso.
- Liberar e informar o resultado continuam só pela API, também na demonstração.
- O login continua sem limite de tentativas. O README pede para não expor o painel na internet.

## Arquivos

| Arquivo | Responsabilidade |
|---|---|
| `compose.demo.yaml`, `application-demo.properties` | Banco separado e configuração do perfil |
| `demo/DemoClock` | Relógio que para no passado, avança e volta ao presente |
| `demo/DemoOrders` | Pedidos fictícios, sempre os mesmos |
| `demo/DemoHistory` | Um mês de cliente e loja simulados |
| `demo/DemoPhone` | Mensagens que cada cliente recebeu |
| `demo/DemoController`, `templates/demo/phone.html` | Tela do celular |
| `README.md`, `LICENSE`, `docs/images/` | Apresentação pública |

---

### Tarefa 1: Trocar o nome

**Arquivos:** todos os que citam o nome antigo, menos os planos das etapas 1 a 3, que são registro histórico.

- [ ] **Passo 1: mudar a pasta e criar a branch**

A pasta muda primeiro porque o Docker Compose usa o nome dela para identificar o banco. Se só o código mudasse, o banco antigo seria reaproveitado e recusaria o usuário novo.

```bash
mv ~/dev/naporta ~/dev/pode-enviar && cd ~/dev/pode-enviar
sed -i '' 's#/dev/naporta/#/dev/pode-enviar/#g' .local/env.sh
sed -i '' 's/^NAPORTA_/PODEENVIAR_/' .env
git checkout -b feat/demo-and-readme
```

- [ ] **Passo 2: trocar o nome no código**

```bash
for kind in main test; do git mv src/$kind/java/dev/naporta src/$kind/java/dev/podeenviar; done
for f in $(git ls-files 'src/*Naporta*'); do git mv "$f" "$(echo "$f" | sed 's/Naporta/PodeEnviar/')"; done
git grep -lIiE 'na ?porta' -- ':!docs/superpowers/plans' | xargs sed -i '' -e 's/Na Porta/Pode Enviar/g' -e 's/NAPORTA/PODEENVIAR/g' -e 's/Naporta/PodeEnviar/g' -e 's/naporta/podeenviar/g'
```

- [ ] **Passo 3: conferir**

```bash
git grep -iE 'na ?porta' -- ':!docs/superpowers/plans' ; git add -A && git diff --cached -M --shortstat
```

Esperado: nenhuma linha da busca e `99 files changed, 282 insertions(+), 282 deletions(-)`.

- [ ] **Passo 4: suíte completa**

Rodar as duas partes, como em "Antes de começar".

Esperado: 900 e 157 testes, sem falhas.

- [ ] **Passo 5: registrar**

```bash
git commit -m "Rename the project, since a delivery company already uses the old name"
```

---

### Tarefa 2: Um mês de história

**Arquivos:**
- Criar: `compose.demo.yaml`, `application-demo.properties`, `demo/DemoClock.java`, `demo/DemoOrders.java`, `demo/DemoPhone.java`, `demo/DemoHistory.java`
- Mudar: `TestcontainersConfiguration.java`, que passa a ser pública
- Teste: `demo/DemoTest.java`, `demo/DemoClockTest.java`, `demo/DemoHistoryTest.java`

- [ ] **Passo 1: escrever os testes**

Em `src/test/java/dev/podeenviar/TestcontainersConfiguration.java`:

````diff
--- a/src/test/java/dev/podeenviar/TestcontainersConfiguration.java
+++ b/src/test/java/dev/podeenviar/TestcontainersConfiguration.java
@@ -6,7 +6,7 @@ import org.springframework.context.annotation.Bean;
 import org.testcontainers.postgresql.PostgreSQLContainer;
 
 @TestConfiguration(proxyBeanMethods = false)
-class TestcontainersConfiguration {
+public class TestcontainersConfiguration {
 
 	@Bean
 	@ServiceConnection
````

`src/test/java/dev/podeenviar/demo/DemoTest.java`:

````java
package dev.podeenviar.demo;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.podeenviar.TestcontainersConfiguration;

@SpringBootTest(properties = "podeenviar.scheduling.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Import(TestcontainersConfiguration.class)
abstract class DemoTest {

}
````

`src/test/java/dev/podeenviar/demo/DemoClockTest.java`:

````java
package dev.podeenviar.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class DemoClockTest {

	private final DemoClock clock = new DemoClock();

	@Test
	void standsStillInThePastAndComesBackToThePresent() {
		var past = Instant.parse("2026-01-01T12:00:00Z");

		clock.holdAt(past);
		assertThat(clock.instant()).isEqualTo(past);

		clock.release();
		assertThat(Duration.between(clock.instant(), Instant.now()).abs()).isLessThan(Duration.ofMinutes(1));
	}

	@Test
	void keepsRunningAfterEachAdvance() {
		clock.advance(Duration.ofHours(4));
		clock.advance(Duration.ofHours(24));

		var ahead = Duration.between(Instant.now(), clock.instant());
		assertThat(ahead).isBetween(Duration.ofHours(28).minusMinutes(1), Duration.ofHours(28).plusMinutes(1));
	}

}
````

`src/test/java/dev/podeenviar/demo/DemoHistoryTest.java`:

````java
package dev.podeenviar.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class DemoHistoryTest extends DemoTest {

	@Autowired
	private DemoHistory history;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void isTheSameEveryTime() {
		assertThat(totals("select status, count(*) from orders group by status"))
			.isEqualTo(Map.of("SEM_RESPOSTA", 4L, "AGUARDANDO", 14L, "CONFIRMADO", 15L, "LIBERADO", 112L, "ENTREGUE", 620L,
					"DEVOLVIDO", 49L, "CANCELADO", 186L));
		assertThat(totals("select return_reason, count(*) from orders where return_reason is not null group by return_reason"))
			.isEqualTo(Map.of("RECUSA", 26L, "AUSENCIA", 16L, "ENDERECO", 7L));
	}

	@Test
	void followsTheRulesOfTheRealSystem() {
		assertThat(count("select count(*) from orders o where not exists (select 1 from messages m"
				+ " where m.order_id = o.id and m.type = 'CONFIRMACAO' and m.status = 'ENVIADA')")).isZero();
		assertThat(count("select count(*) from order_history l where l.to_status = 'LIBERADO'"
				+ " and l.from_status <> 'CONFIRMADO'")).isZero();
		assertThat(count("select count(*) from orders o where o.status <> (select h.to_status from order_history h"
				+ " where h.order_id = o.id order by h.id desc limit 1)")).isZero();
	}

	@Test
	void fillsTheLastThirtyDaysAndNothingAfterNow() {
		assertThat(count("select count(*) from orders where created_at < now() - interval '30 days 5 minutes'")).isZero();
		assertThat(count("select count(*) from order_history where happened_at > now()")).isZero();
		assertThat(count("select count(distinct created_at::date) from orders")).isGreaterThanOrEqualTo(30);
	}

	@Test
	void refusesADatabaseThatAlreadyHasOrders() {
		assertThatIllegalStateException().isThrownBy(history::afterSingletonsInstantiated)
			.withMessageContaining("banco vazio");
	}

	private long count(String sql) {
		return jdbc.sql(sql).query(Long.class).single();
	}

	private Map<String, Long> totals(String sql) {
		return jdbc.sql(sql)
			.query((row, line) -> Map.entry(row.getString(1), row.getLong(2)))
			.list()
			.stream()
			.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest='Demo*Test'`

Esperado: `COMPILATION ERROR`, porque `DemoClock` e `DemoHistory` não existem.

- [ ] **Passo 3: banco e configuração do perfil**

`compose.demo.yaml`:

````yaml
name: podeenviar-demo
services:
  postgres:
    image: 'postgres:18'
    environment:
      - 'POSTGRES_DB=podeenviar'
      - 'POSTGRES_USER=podeenviar'
      - 'POSTGRES_PASSWORD=podeenviar'
    ports:
      - '127.0.0.1::5432'
    tmpfs:
      - '/var/lib/postgresql'
````

`src/main/resources/application-demo.properties`:

````properties
server.address=127.0.0.1
spring.docker.compose.file=compose.demo.yaml
spring.docker.compose.start.skip=never
spring.docker.compose.start.arguments=--force-recreate
spring.docker.compose.stop.command=down
podeenviar.api-key=demo-key-only-for-this-computer-000
podeenviar.panel.username=loja
podeenviar.panel.password=demonstracao
podeenviar.scheduling.messages-every=1s
podeenviar.scheduling.deadlines-every=1s
logging.level.dev.podeenviar.message.SimulatedChannel=warn
````

- [ ] **Passo 4: relógio, pedidos e mensagens**

`src/main/java/dev/podeenviar/demo/DemoClock.java`:

````java
package dev.podeenviar.demo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Primary
@Component
@Profile("demo")
class DemoClock extends Clock {

	private static final Clock PRESENT = Clock.tickMillis(ZoneOffset.UTC);

	private volatile Clock current = PRESENT;

	void holdAt(Instant at) {
		current = Clock.fixed(at, ZoneOffset.UTC);
	}

	void release() {
		current = PRESENT;
	}

	synchronized void advance(Duration duration) {
		current = Clock.offset(current, duration);
	}

	@Override
	public Instant instant() {
		return current.instant();
	}

	@Override
	public ZoneId getZone() {
		return current.getZone();
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return current.withZone(zone);
	}

}
````

`src/main/java/dev/podeenviar/demo/DemoOrders.java`:

````java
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
````

`src/main/java/dev/podeenviar/demo/DemoPhone.java`:

````java
package dev.podeenviar.demo;

import java.time.Instant;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
class DemoPhone {

	record Message(String text, Instant sentAt) {

		String body() {
			return text.substring(0, text.lastIndexOf(' '));
		}

		String link() {
			return text.substring(text.lastIndexOf(' ') + 1);
		}

		String token() {
			return text.substring(text.lastIndexOf('/') + 1);
		}

	}

	private final JdbcClient jdbc;

	DemoPhone(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	List<Message> messages(String number) {
		return jdbc.sql("""
				select m.text, m.sent_at from messages m join orders o on o.id = m.order_id
				where o.number = :number and m.status = 'ENVIADA'
				order by m.sent_at""").param("number", number).query(Message.class).list();
	}

}
````

- [ ] **Passo 5: a simulação**

Uma fila guarda o que ainda vai acontecer, em ordem de horário. O relógio para em cada acontecimento, e a ação usa o serviço real. O cliente simulado só responde pelo link que recebeu na mensagem. Isso roda antes de o servidor aceitar visitas e antes de as tarefas agendadas começarem.

`src/main/java/dev/podeenviar/demo/DemoHistory.java`:

````java
package dev.podeenviar.demo;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.podeenviar.deadline.DeadlineJob;
import dev.podeenviar.message.MessageSender;
import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;
import dev.podeenviar.order.ReturnReason;

@Component
@Profile("demo")
class DemoHistory implements SmartInitializingSingleton {

	private static final Logger log = LoggerFactory.getLogger(DemoHistory.class);

	private static final int ORDERS = 1000;

	private static final Duration LENGTH = Duration.ofDays(30);

	private record Step(Instant at, int sequence, Runnable action) {

	}

	private final PriorityQueue<Step> steps = new PriorityQueue<>(
			Comparator.comparing(Step::at).thenComparing(Step::sequence));

	private final Random random = new Random(2026);

	private final DemoClock clock;

	private final DemoOrders orders;

	private final DemoPhone phone;

	private final OrderService service;

	private final MessageSender sender;

	private final DeadlineJob deadlines;

	private final JdbcClient jdbc;

	private int sequence;

	DemoHistory(DemoClock clock, DemoOrders orders, DemoPhone phone, OrderService service, MessageSender sender,
			DeadlineJob deadlines, JdbcClient jdbc) {
		this.clock = clock;
		this.orders = orders;
		this.phone = phone;
		this.service = service;
		this.sender = sender;
		this.deadlines = deadlines;
		this.jdbc = jdbc;
	}

	@Override
	public void afterSingletonsInstantiated() {
		if (jdbc.sql("select exists (select 1 from orders)").query(Boolean.class).single()) {
			throw new IllegalStateException("O perfil demo só roda em um banco vazio, "
					+ "para não misturar pedidos inventados com pedidos reais.");
		}
		var end = clock.instant();
		var start = end.minus(LENGTH);
		for (var hour = start; hour.isBefore(end); hour = hour.plus(Duration.ofHours(1))) {
			at(hour, this::runJobs);
		}
		for (var order = 0; order < ORDERS; order++) {
			at(start.plusSeconds(random.nextLong(LENGTH.toSeconds())), this::placeOrder);
		}
		while (!steps.isEmpty() && !steps.peek().at().isAfter(end)) {
			var step = steps.poll();
			clock.holdAt(step.at());
			step.action().run();
		}
		steps.clear();
		clock.release();
		log.info("demo ready with {} fictional orders", ORDERS);
	}

	private void runJobs() {
		deadlines.apply();
		sender.sendDue();
	}

	private void placeOrder() {
		var number = service.create(orders.next()).order().number();
		sender.sendDue();
		var luck = random.nextInt(100);
		if (luck < 70) {
			later(minutes(2, 235), () -> customerAnswers(number));
		}
		else if (luck < 80) {
			later(minutes(305, 1200), () -> customerAnswers(number));
		}
		else {
			later(minutes(1560, 4320), () -> shopCalls(number));
		}
	}

	private void customerAnswers(String number) {
		var token = phone.messages(number).getLast().token();
		if (happens(12)) {
			service.cancelByCustomer(token);
			return;
		}
		if (happens(6)) {
			service.correctAddress(token, orders.correction());
		}
		service.confirmByCustomer(token);
		later(minutes(240, 1200), () -> ship(number));
	}

	private void shopCalls(String number) {
		if (happens(40)) {
			service.cancelByShop(number, "Não atendeu às ligações");
			return;
		}
		service.confirmByShop(number, "Confirmou por telefone");
		later(minutes(240, 1200), () -> ship(number));
	}

	private void ship(String number) {
		service.release(number);
		later(minutes(2880, 8640), () -> finish(number));
	}

	private void finish(String number) {
		var luck = random.nextInt(100);
		if (luck < 91) {
			service.recordResult(number, OrderStatus.ENTREGUE, null);
			return;
		}
		var reason = luck < 96 ? ReturnReason.RECUSA : luck < 99 ? ReturnReason.AUSENCIA : ReturnReason.ENDERECO;
		service.recordResult(number, OrderStatus.DEVOLVIDO, reason);
	}

	private boolean happens(int percent) {
		return random.nextInt(100) < percent;
	}

	private Duration minutes(int from, int to) {
		return Duration.ofMinutes(random.nextInt(from, to));
	}

	private void later(Duration delay, Runnable action) {
		at(clock.instant().plus(delay), action);
	}

	private void at(Instant at, Runnable action) {
		steps.add(new Step(at, sequence++, action));
	}

}
````

- [ ] **Passo 6: rodar e ver passar**

Rodar: `./mvnw -q test -Dtest='Demo*Test'`

Esperado: 6 testes, sem falhas.

- [ ] **Passo 7: registrar**

```bash
git add -A && git commit -m "Fill the demo with a month of orders that went through the real rules"
```

---

### Tarefa 3: O celular do cliente

**Arquivos:**
- Criar: `demo/DemoController.java`, `templates/demo/phone.html`
- Mudar: `demo/DemoPhone.java`, `WebSecurity.java`, `static/assets/app.css`
- Teste: `demo/DemoPageTest.java`, `WebSecurityTest.java`

- [ ] **Passo 1: escrever os testes**

O teste de segurança roda sem o perfil `demo` e confere que a tela é negada.

`src/test/java/dev/podeenviar/demo/DemoPageTest.java`:

````java
package dev.podeenviar.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.podeenviar.order.OrderService;
import dev.podeenviar.order.OrderStatus;

@DirtiesContext
class DemoPageTest extends DemoTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private DemoPhone phone;

	@Autowired
	private OrderService orders;

	private String number;

	@BeforeEach
	void placeOrder() {
		number = post("/demo/orders").getResponse().getRedirectedUrl().replace("/demo?order=", "");
	}

	@Test
	void deliversTheMessageWithTheRealLink() {
		var link = phone.messages(number).getFirst().link();

		assertThat(open(number)).hasStatusOk()
			.bodyText()
			.contains("Recebemos o pedido " + number, "href=\"" + link + "\"", ">Aguardando<");
		assertThat(mvc.get().uri(link)).hasStatusOk().bodyText().contains("confirma seu pedido?");
	}

	@Test
	void showsTheReminderAndTheEndOfTheDeadlineWhenTheTimeMoves() {
		assertThat(post("/demo/clock?step=HOURS&order=" + number)).hasRedirectedUrl("/demo?order=" + number);
		assertThat(phone.messages(number)).hasSize(2);
		assertThat(open(number)).bodyText().contains("ainda espera sua resposta");

		post("/demo/clock?step=DAY&order=" + number);
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
	}

	@Test
	void opensTheNewestOrderWhenNoneIsChosen() {
		assertThat(mvc.get().uri("/demo")).bodyText().contains("Recebemos o pedido " + number);
	}

	@Test
	void doesNotFindAnOrderThatDoesNotExist() {
		assertThat(open("inventado")).hasStatus(404);
	}

	@Test
	void refusesFormsSentByOtherSites() {
		assertThat(mvc.post().uri("/demo/orders")).hasStatus(403);
	}

	private MvcTestResult open(String number) {
		return mvc.get().uri("/demo?order=" + number).exchange();
	}

	private MvcTestResult post(String path) {
		return mvc.post().uri(path).with(csrf()).exchange();
	}

}
````

Em `src/test/java/dev/podeenviar/WebSecurityTest.java`:

````diff
--- a/src/test/java/dev/podeenviar/WebSecurityTest.java
+++ b/src/test/java/dev/podeenviar/WebSecurityTest.java
@@ -56,9 +56,10 @@ class WebSecurityTest extends IntegrationTest {
 			.hasRedirectedUrl("/panel/login?logout");
 	}
 
-	@Test
-	void deniesRoutesNobodyOpened() {
-		assertThat(mvc.get().uri("/actuator")).hasStatus(403);
+	@ParameterizedTest
+	@ValueSource(strings = { "/actuator", "/demo", "/demo/orders" })
+	void deniesRoutesNobodyOpened(String path) {
+		assertThat(mvc.get().uri(path)).hasStatus(403);
 	}
 
 	@ParameterizedTest
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest='DemoPageTest,WebSecurityTest'`

Esperado: 25 testes, com 5 erros em `DemoPageTest`. Os de `WebSecurityTest` já passam, porque rota que ninguém liberou é negada.

- [ ] **Passo 3: clientes na consulta**

Em `src/main/java/dev/podeenviar/demo/DemoPhone.java`:

````diff
--- a/src/main/java/dev/podeenviar/demo/DemoPhone.java
+++ b/src/main/java/dev/podeenviar/demo/DemoPhone.java
@@ -2,22 +2,25 @@ package dev.podeenviar.demo;
 
 import java.time.Instant;
 import java.util.List;
+import java.util.Optional;
 
 import org.springframework.context.annotation.Profile;
 import org.springframework.jdbc.core.simple.JdbcClient;
 import org.springframework.stereotype.Component;
 
+import dev.podeenviar.order.OrderStatus;
+
 @Component
 @Profile("demo")
 class DemoPhone {
 
 	record Message(String text, Instant sentAt) {
 
-		String body() {
+		public String body() {
 			return text.substring(0, text.lastIndexOf(' '));
 		}
 
-		String link() {
+		public String link() {
 			return text.substring(text.lastIndexOf(' ') + 1);
 		}
 
@@ -27,12 +30,29 @@ class DemoPhone {
 
 	}
 
+	record Customer(String number, String customerName, String customerPhone, OrderStatus status) {
+
+	}
+
 	private final JdbcClient jdbc;
 
 	DemoPhone(JdbcClient jdbc) {
 		this.jdbc = jdbc;
 	}
 
+	List<Customer> newestCustomers() {
+		return jdbc.sql("select number, customer_name, customer_phone, status from orders order by id desc limit 6")
+			.query(Customer.class)
+			.list();
+	}
+
+	Optional<Customer> customer(String number) {
+		return jdbc.sql("select number, customer_name, customer_phone, status from orders where number = :number")
+			.param("number", number)
+			.query(Customer.class)
+			.optional();
+	}
+
 	List<Message> messages(String number) {
 		return jdbc.sql("""
 				select m.text, m.sent_at from messages m join orders o on o.id = m.order_id
````

- [ ] **Passo 4: acesso e controlador**

Em `src/main/java/dev/podeenviar/WebSecurity.java`:

````diff
--- a/src/main/java/dev/podeenviar/WebSecurity.java
+++ b/src/main/java/dev/podeenviar/WebSecurity.java
@@ -2,6 +2,7 @@ package dev.podeenviar;
 
 import org.springframework.context.annotation.Bean;
 import org.springframework.context.annotation.Configuration;
+import org.springframework.context.annotation.Profile;
 import org.springframework.core.annotation.Order;
 import org.springframework.security.config.annotation.web.builders.HttpSecurity;
 import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
@@ -20,6 +21,16 @@ class WebSecurity {
 
 	private static final String ONLY_THIS_SITE = "default-src 'self'; form-action 'self'; base-uri 'none'; object-src 'none'; frame-ancestors 'none'";
 
+	@Bean
+	@Order(0)
+	@Profile("demo")
+	SecurityFilterChain demo(HttpSecurity http) throws Exception {
+		return http.securityMatcher("/demo/**")
+			.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
+			.headers(WebSecurity::protect)
+			.build();
+	}
+
 	@Bean
 	@Order(1)
 	SecurityFilterChain panel(HttpSecurity http) throws Exception {
````

`src/main/java/dev/podeenviar/demo/DemoController.java`:

````java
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

		private final Duration duration;

		Step(int hours) {
			this.duration = Duration.ofHours(hours);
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
		clock.advance(step.duration);
		deadlines.apply();
		sender.sendDue();
		return backTo(order, redirect);
	}

	private String backTo(String order, RedirectAttributes redirect) {
		redirect.addAttribute("order", order);
		return "redirect:/demo";
	}

}
````

- [ ] **Passo 5: página e estilo**

`src/main/resources/templates/demo/phone.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head('Celular do cliente · Pode Enviar')}"></head>
<body>
<main class="demo">
	<div class="stack">
		<div class="brand"><svg th:replace="~{fragments :: icon('package-check')}"></svg> Pode Enviar</div>
		<div>
			<h1>Celular do cliente</h1>
			<p class="muted">Demonstração com dados inventados, que somem quando o programa para. O link da mensagem abre a página de verdade.</p>
		</div>
		<section class="card stack">
			<form method="post" th:action="@{/demo/orders}">
				<button class="button primary">Fazer um pedido</button>
			</form>
			<form method="post" th:action="@{/demo/clock(order=${owner.number})}">
				<p>O cliente não responde? Avance o relógio. O lembrete sai em 4 horas, e o prazo acaba em 24.</p>
				<div class="pair">
					<button class="button" name="step" value="HOURS">Avançar 4 horas</button>
					<button class="button" name="step" value="DAY">Avançar 1 dia</button>
				</div>
				<small>Relógio da demonstração: [[${@format.moment(now)}]]. Ele anda para todos os pedidos.</small>
			</form>
		</section>
	</div>
	<section class="phone" aria-labelledby="sender">
		<header>
			<h2 id="sender" th:text="${store}"></h2>
			<small>para [[${owner.customerName}]], [[${@format.phone(owner.customerPhone)}]]</small>
		</header>
		<p class="empty" th:if="${messages.isEmpty()}">A mensagem está a caminho. Recarregue a página.</p>
		<ol th:unless="${messages.isEmpty()}">
			<li th:each="message : ${messages}">
				[[${message.body()}]]
				<a target="_blank" rel="noopener" th:href="${message.link()}" th:text="${message.link()}"></a>
				<small th:text="${@format.moment(message.sentAt)}"></small>
			</li>
		</ol>
	</section>
	<div class="stack">
		<section class="card">
			<h2>Painel da loja</h2>
			<dl class="facts">
				<dt>Usuário</dt>
				<dd>loja</dd>
				<dt>Senha</dt>
				<dd>demonstracao</dd>
			</dl>
			<a class="button" th:href="@{/panel/orders/{number}(number=${owner.number})}">Ver o pedido [[${owner.number}]] no painel</a>
		</section>
		<section class="card">
			<h2>Últimos clientes</h2>
			<nav class="customers" aria-label="Últimos clientes">
				<a class="item" th:each="customer : ${customers}" th:href="@{/demo(order=${customer.number})}" th:aria-current="${customer.number == owner.number} ? 'page'">
					[[${customer.customerName}]], pedido [[${customer.number}]]
					<span class="pill" th:classappend="${customer.status.name() == 'SEM_RESPOSTA'} ? 'attention'" th:text="#{${'status.' + customer.status}}"></span>
				</a>
			</nav>
		</section>
	</div>
</main>
</body>
</html>
````

Em `src/main/resources/static/assets/app.css`:

````diff
--- a/src/main/resources/static/assets/app.css
+++ b/src/main/resources/static/assets/app.css
@@ -532,6 +532,82 @@ td small {
 	display: block;
 }
 
+.demo {
+	display: grid;
+	grid-template:
+		'play phone' auto
+		'more phone' 1fr / minmax(0, 1fr) 23rem;
+	gap: 1.25rem 2.5rem;
+	max-width: 64rem;
+	margin: 0 auto;
+	padding: 1.75rem 2rem;
+}
+
+.demo > .stack:first-child {
+	grid-area: play;
+}
+
+.demo > .stack:last-child {
+	grid-area: more;
+	align-content: start;
+}
+
+.demo .customers {
+	margin: 0.5rem -0.625rem -0.5rem;
+}
+
+.demo .item .pill {
+	margin-left: auto;
+}
+
+.demo .facts {
+	margin-bottom: 0.875rem;
+}
+
+.phone {
+	grid-area: phone;
+	display: flex;
+	flex-direction: column;
+	min-height: 38rem;
+	border: 0.5rem solid var(--soft);
+	border-radius: 2.25rem;
+	background: var(--panel);
+	box-shadow: var(--shadow);
+	overflow: hidden;
+}
+
+.phone header {
+	padding: 1rem 1.25rem;
+	border-bottom: 1px solid var(--line);
+}
+
+.phone small {
+	display: block;
+}
+
+.phone ol {
+	display: grid;
+	grid-template-columns: minmax(0, 1fr);
+	gap: 0.875rem;
+	padding: 1.25rem;
+}
+
+.phone li {
+	padding: 0.75rem 0.875rem;
+	border-radius: 0.25rem 1rem 1rem;
+	background: var(--bg);
+}
+
+.phone li a {
+	display: block;
+	overflow: hidden;
+	margin: 0.375rem 0;
+	font-weight: 550;
+	text-overflow: ellipsis;
+	text-underline-offset: 3px;
+	white-space: nowrap;
+}
+
 @media (max-width: 56rem) {
 	.shell,
 	.columns {
@@ -562,6 +638,15 @@ td small {
 	.numbers {
 		grid-template-columns: 1fr 1fr;
 	}
+
+	.demo {
+		grid-template: 'play' auto 'phone' auto 'more' auto / minmax(0, 1fr);
+		padding: 1.25rem 1rem;
+	}
+
+	.phone {
+		min-height: 0;
+	}
 }
 
 @media (max-width: 40rem) {
````

- [ ] **Passo 6: suíte completa**

Rodar as duas partes, como em "Antes de começar".

Esperado: 900 e 170 testes, sem falhas.

- [ ] **Passo 7: registrar**

```bash
git add -A && git commit -m "Let a visitor play the customer and move the clock"
```

---

### Tarefa 4: README, licença e prova em outra máquina

**Arquivos:**
- Criar: `README.md`, `LICENSE`, cinco imagens em `docs/images/`
- Mudar: `.github/workflows/ci.yml`, `docs/superpowers/specs/2026-12-27-naporta-v1-design.md`

- [ ] **Passo 1: escrever**

`README.md`:

````markdown
# Pode Enviar

Pode Enviar ("good to ship" in Portuguese) is for online stores that take payment on delivery. Before a parcel leaves, it asks the customer to confirm the order. Only a confirmed order can be released for shipping.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/phone-dark.png">
  <img src="docs/images/phone-light.png" alt="The demo: buttons to place an order and move the clock, next to a phone with the confirmation message and the reminder">
</picture>

*The demo lets you play the customer. The screens are in Portuguese because they are made for Brazilian stores, and all the data is fictional.*

## Why

With payment on delivery, the customer has not paid anything yet, so refusing the parcel costs them nothing. The store pays the freight both ways. The manual fix is to message or call every customer before shipping.

How often it happens is hard to pin down. The numbers I found come from companies that sell services for this market, and they do not agree with each other. I found no independent number for Brazil.

## How it works

| Step | What happens |
|---|---|
| The store sends an order | The order and its confirmation message are saved in one transaction |
| The customer opens the link | They confirm, fix the address or cancel. No login, no app |
| Nobody answers | One reminder after 4 hours. After 24 hours the order goes to a list for the store to call. It is never cancelled by itself |
| The store asks to ship | Only a confirmed order is released, with the final address for the label |
| The store records the result | The panel shows how much freight was lost, and how much was avoided |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/panel-dark.png">
  <img src="docs/images/panel-light.png" alt="The store panel: refusal rate, return rate, lost and avoided freight, and the orders that nobody answered">
</picture>

*The panel opens on the orders that need a person.*

<img src="docs/images/customer.png" width="300" alt="The customer page on a phone: items, amount to pay, address, and a button to confirm">

*The page behind the link. Opening it never changes the order, because messaging apps open links on their own to show a preview.*

## When two things happen at once

This is where most of the work went. The tests start both actions of each row at the same moment, 100 times, on a real PostgreSQL:

| At the same time | What must be true |
|---|---|
| The store sends the same order twice | One order and one message |
| The customer cancels and the store ships | Only one wins, and the other is told what happened |
| The customer fixes the address and the store ships | The label never has an address that was already replaced |
| The customer answers as the deadline ends | The answer is kept |
| The customer answers as the last attempt to send the message fails | The answer is kept |
| Two message senders run together | The message goes out once |
| Two deadline jobs run together | One reminder |
| Someone reads the order while it changes | The status always matches the history |

A message that was not sent yet survives if the program stops. After 5 failed attempts, the order goes to the store's list instead. What the queue does not promise is to send only once: if the program stops between sending a message and writing that down, the customer gets it again. The link is the same, so the order does not change.

## Try it

You need Java 25 and Docker running.

```bash
git clone https://github.com/guttovms/pode-enviar.git
cd pode-enviar
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Open http://localhost:8080/demo. The demo has its own temporary database, only answers on your computer, and deletes everything when it stops.

1. Click **Fazer um pedido** to place an order, then open the link on the phone and answer as the customer.
2. Place another order and do not answer. **Avançar 4 horas** moves the clock 4 hours and brings the reminder. **Avançar 1 dia** ends the deadline.
3. Open the store panel with user `loja` and password `demonstracao`.
4. Ask to ship the first order. Before the customer confirms, the answer is 409. After that, it is 200 with the address:

```bash
curl -X POST http://localhost:8080/api/orders/2001/release \
  -H 'X-Api-Key: demo-key-only-for-this-computer-000'
```

### Where the demo numbers come from

The demo starts with 1,000 orders over 30 days. They are not rows copied into the database: a simulated customer and a simulated store use the same code as real ones, with the clock moved to the past. The draw has a fixed seed, so everyone sees the same totals.

I made up how people behave:

| Behavior | Share |
|---|---|
| Answer within 4 hours, after the reminder, or never | 70%, 10%, 20% |
| Cancel, among those who answer | 12% |
| Confirm by phone, among those who never answered | 60% |
| Delivered, refused, nobody home, wrong address | 91%, 5%, 3%, 1% |

So the demo shows that the system works. **It does not show that asking for confirmation reduces refusals.** That needs a real store.

## Use the API

To run it without the demo, copy `.env.example` to `.env`, fill in the key and the password, and start it with `./mvnw spring-boot:run`. Every call needs the `X-Api-Key` header.

| Call | Answer |
|---|---|
| `POST /api/orders` | 201 for a new order, 200 for the same order again, 409 if the number exists with other content |
| `GET /api/orders/{number}` | Status and history |
| `POST /api/orders/{number}/release` | 200 with the final address, or 409 with the current status |
| `POST /api/orders/{number}/decision` | Confirms or cancels for the store, with a reason |
| `POST /api/orders/{number}/result` | Records that it was delivered or returned |

## Privacy

- The customer link has a random 256-bit code. The page asks not to be indexed and does not tell other sites its address.
- After the order ships or is cancelled, the page stops showing the address.
- Logs have the order number, never the name, phone, address or link.
- A route that nobody allowed is denied.

## Limits

- **Messages are simulated.** There is no WhatsApp, SMS or email yet, so a store cannot use it with real customers.
- There is one store and one panel user, and nothing limits password attempts. Do not put it on the internet with real data.
- The panel does not refresh by itself.
- The 4 hours, the 24 hours and the 5 attempts to send a message are first guesses. You can change them in `application.properties`.
- Avoided freight is a high estimate: some customers who cancelled might have accepted the parcel.

## Code

Java 25, Spring Boot 4.2, PostgreSQL 18, Flyway, Thymeleaf, JUnit and Testcontainers.

| Package | Contents |
|---|---|
| `order` | Statuses, allowed changes and history. Every change goes through one service |
| `message` | Message queue, new attempts and the channel |
| `deadline` | Reminder and end of the deadline |
| `confirmation` | Customer page |
| `panel` | Store panel |
| `api` | Routes for the store |
| `demo` | Simulated month and phone, only in the `demo` profile |

The design and the plans are in `docs/superpowers`, in Portuguese. To run the tests, with Docker running:

```bash
./mvnw verify
```

## License

[MIT](LICENSE). The Onest font has [its own license](src/main/resources/static/assets/onest-LICENSE.txt).
````

`LICENSE`:

````text
MIT License

Copyright (c) 2026 Gustavo Ventura da Silva

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
````

Em `.github/workflows/ci.yml`:

````diff
--- a/.github/workflows/ci.yml
+++ b/.github/workflows/ci.yml
@@ -24,3 +24,8 @@ jobs:
           java-version: 25
           cache: maven
       - run: ./mvnw -B verify
+      - name: Start the demo as the README says
+        run: |
+          ./mvnw -B -ntp spring-boot:run -Dspring-boot.run.profiles=demo &
+          curl -sS --fail --retry 60 --retry-delay 2 --retry-all-errors -o demo.html http://localhost:8080/demo
+          grep 'Recebemos o pedido 2000' demo.html
````

Em `docs/superpowers/specs/2026-12-27-naporta-v1-design.md`:

````diff
--- a/docs/superpowers/specs/2026-12-27-naporta-v1-design.md
+++ b/docs/superpowers/specs/2026-12-27-naporta-v1-design.md
@@ -1,12 +1,12 @@
 # Pode Enviar v1: desenho
 
-Data: 2026-12-27. Desenho geral aprovado; este documento detalha as decisões e aguarda revisão. O nome é provisório.
+Data: 2026-12-27. Desenho geral aprovado; este documento detalha as decisões e foi atualizado a cada etapa. O nome era Na Porta e mudou na etapa 4, porque existe uma empresa brasileira de entregas chamada naPorta.
 
 ## 1. Objetivo
 
 Evitar que uma loja despache um pedido com pagamento na entrega que o cliente não quer mais. O sistema pede a confirmação do cliente, só libera o envio depois dela e mostra quanto frete foi perdido e evitado.
 
-**A dor:** nesse tipo de venda o cliente não pagou nada, então recusar o pacote não custa nada a ele, e a loja paga o frete de ida e de volta. Uma empresa de logística da Índia relata cerca de 26% de devolução nesses pedidos, contra menos de 2% nos pagos antes ([citado aqui](https://monochat.ai/blog/cod-order-confirmation-whatsapp)). Um guia do setor fala em 15% a 30% na América Latina ([fonte](https://fufills.com/en/cash-on-delivery-latin-america-guide)). Os dois números vêm de empresas que vendem solução para o problema. Não encontramos um dado do Brasil.
+**A dor:** nesse tipo de venda o cliente não pagou nada, então recusar o pacote não custa nada a ele, e a loja paga o frete de ida e de volta. Uma empresa de logística da Índia relata cerca de 26% de devolução nesses pedidos, contra menos de 2% nos pagos antes ([citado aqui](https://monochat.ai/blog/cod-order-confirmation-whatsapp)). Um guia do setor fala em 15% a 30% na América Latina ([fonte](https://fufills.com/en/cash-on-delivery-latin-america-guide)). Os dois números vêm de empresas que vendem solução para o problema, e a segunda publica valores diferentes em outras páginas, então o README não cita nenhum. Não encontramos um dado do Brasil.
 
 **Público:** loja brasileira que vende com pagamento na entrega e hoje confirma os pedidos um a um, por mensagem ou ligação. As telas são em português.
 
@@ -172,7 +172,11 @@ A fila garante que a mensagem não se perde. Ela não garante envio único, e o
 
 ## 11. Demonstração
 
-O perfil `demo` cria 1.000 pedidos fictícios, sempre os mesmos, e avança o relógio para gerar um histórico. Uma tela de "celular do cliente" mostra as mensagens e abre o link real.
+O perfil `demo` cria 1.000 pedidos fictícios, sempre os mesmos, e avança o relógio para gerar um histórico de 30 dias. O histórico passa pelo mesmo serviço, pela mesma fila e pelos mesmos prazos do sistema real, sem gravar nada direto no banco.
+
+Uma tela de "celular do cliente" mostra as mensagens e abre o link real. Ela também faz um pedido novo e avança o relógio 4 horas ou 1 dia.
+
+A tela mostra mensagens sem pedir senha, então existem três proteções: a rota só existe no perfil `demo`, o programa só atende o próprio computador, e o perfil se recusa a usar um banco que já tenha pedidos. O banco da demonstração é separado, fica na memória e é recriado a cada início.
 
 O comportamento dos clientes simulados é inventado, e as proporções ficarão no README. A demonstração prova que o sistema funciona. **Ela não prova que a confirmação reduz recusas**, e nenhum percentual de redução será publicado.
 
@@ -188,4 +192,3 @@ Cada etapa termina com os testes passando e pode ser mostrada sozinha.
 ## 13. Antes de começar
 
 - Instalar o Java 25 e um programa que rode contêineres, exigido pelo Testcontainers.
-- Confirmar o nome.
````

- [ ] **Passo 2: tirar as fotos**

Com a demonstração recém-iniciada em outro terminal (`./mvnw spring-boot:run -Dspring-boot.run.profiles=demo`), salvar o script abaixo fora do repositório, como `/tmp/shots.mjs`, e rodar. A ordem importa: o painel é fotografado antes de o relógio avançar.

```js
import { createRequire } from 'node:module';

const [, , playwright, folder] = process.argv;
const { chromium } = createRequire(import.meta.url)(playwright);
const site = 'http://localhost:8080';
const browser = await chromium.launch();
const desktop = { viewport: { width: 1280, height: 800 }, deviceScaleFactor: 2 };

const page = await browser.newPage(desktop);
const both = async name => {
	for (const colorScheme of ['light', 'dark']) {
		await page.emulateMedia({ colorScheme });
		await page.evaluate(() => document.fonts.ready);
		await page.screenshot({ path: `${folder}/${name}-${colorScheme}.png` });
	}
};

await page.goto(`${site}/panel/orders`);
await page.fill('#username', 'loja');
await page.fill('#password', 'demonstracao');
await page.click('button.primary');
await both('panel');

await page.goto(`${site}/demo`);
await page.click('text=Fazer um pedido');
const link = await page.getAttribute('.phone li a', 'href');
await page.click('text=Avançar 4 horas');
await both('phone');

const phone = await browser.newPage({ viewport: { width: 390, height: 760 }, deviceScaleFactor: 2, colorScheme: 'light' });
await phone.goto(link);
await phone.evaluate(() => document.fonts.ready);
await phone.screenshot({ path: `${folder}/customer.png` });
await browser.close();
```

```bash
mkdir -p docs/images && node /tmp/shots.mjs $(ls -d ~/dev/contesta/node_modules/.pnpm/playwright@*/node_modules/playwright | head -1) docs/images && ls docs/images
```

Esperado: `customer.png`, `panel-dark.png`, `panel-light.png`, `phone-dark.png` e `phone-light.png`. Abrir as cinco e conferir que nada está cortado.

- [ ] **Passo 3: registrar**

```bash
git add -A && git commit -m "Explain the project, how to try it and what it does not prove"
```

- [ ] **Passo 4: seguir o README em uma cópia nova**

Parar a demonstração do passo 2. Depois, em uma pasta sem `.env`:

```bash
git clone -q ~/dev/pode-enviar /tmp/visitor && cd /tmp/visitor && source ~/dev/pode-enviar/.local/env.sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

| O que fazer | O que precisa acontecer |
|---|---|
| Rodar o `curl` do README antes de confirmar o pedido 2001 | 409, com `"orderStatus":"aguardando"` |
| Confirmar o pedido 2001 pelo link e rodar de novo | 200, com o endereço |
| Fechar o terminal à força e iniciar outra vez | Inicia normalmente, com os mesmos 1.000 pedidos |
| Parar com Ctrl+C e rodar `docker ps -a` | Nenhum contêiner `podeenviar-demo` |

---

### Tarefa 5: Conferir no navegador e revisar

- [ ] **Passo 1: percorrer as telas**

Em 1280 e 390 pixels, nas aparências clara e escura:

| Onde | O que fazer | O que precisa acontecer |
|---|---|---|
| `/demo` | "Fazer um pedido" | A mensagem aparece na hora, inteira, dentro do celular |
| Link da mensagem | Abrir e confirmar | A página real, em outra aba, e "Pedido confirmado" |
| `/demo` | Outro pedido e "Avançar 4 horas" | Segunda mensagem, com o lembrete |
| `/demo` | "Avançar 1 dia" | Situação "Sem resposta" |
| "Ver o pedido no painel" | Entrar com `loja` e `demonstracao` | Abre direto no pedido |
| Endereço da rede, por exemplo `http://192.168.0.10:8080/demo` | Abrir | Não responde |

Passar o axe em cada tela. **Conferir texto cortado olhando a foto ou medindo os elementos:** no protótipo, as mensagens ficaram cortadas na borda do celular com todos os testes e o axe verdes, porque o excesso fica escondido e não gera rolagem.

- [ ] **Passo 2: procurar dados nos registros**

O log da demonstração não pode ter telefone, link, senha nem chave, e não deve ter WARN nem ERROR.

- [ ] **Passo 3: revisão**

Rodar `/code-review` e `/security-review` no diff da branch, corrigir os achados confirmados com um teste para cada um e repetir a suíte completa. Revisar também as correções: na etapa 3, uma delas criou um defeito novo.

- [ ] **Passo 4: mostrar ao Gustavo e pedir o OK para juntar com `main`**

Enviar as fotos e o README. Só depois do OK:

```bash
git checkout main && git merge --no-ff feat/demo-and-readme -m "Merge the demo and the README" && git branch -d feat/demo-and-readme
```

---

### Tarefa 6: Publicar

**Só começa com um OK próprio.** Publicar não tem volta: mesmo apagado, o conteúdo pode ter sido copiado.

- [ ] **Passo 1: última varredura, no histórico inteiro**

```bash
git log --all --format='%ae%n%ce' | sort -u
git log --all --format= -G'(API_KEY|PASSWORD)=[^ $`<]{8,}' --name-only | sort -u
git log --all --format= --name-only | grep -E '^\.env$|^\.local/|\.pem$|\.key$'
git log --all --format= -G'/Users/|gmail|@hotmail' --name-only | sort -u
```

Esperado: só endereços `users.noreply.github.com` na primeira. Na segunda, só `compose.yaml`, `compose.demo.yaml` e dois planos, por causa da senha do banco local, que é pública de propósito e só vale no próprio computador. Nada na terceira. Na quarta, só este plano, porque ele contém os termos procurados. Qualquer outro arquivo precisa ser aberto e explicado antes de seguir. Procurar também nomes de empresas e dados pessoais, sem escrever esses termos em nenhum arquivo do repositório.

- [ ] **Passo 2: criar como privado e ver o CI passar**

O `credential.helper` é trocado só neste comando, para usar a conta do `gh` e não outra que o computador tenha guardada.

```bash
gh auth status --active
gh repo create guttovms/pode-enviar --private --source . --remote origin --description "Confirms cash-on-delivery orders before they ship. Java, Spring Boot and PostgreSQL"
git -c credential.helper= -c credential.helper='!gh auth git-credential' push -u origin main
sleep 10; gh run watch --exit-status "$(gh run list --limit 1 --json databaseId -q '.[0].databaseId')"
```

Esperado: conta `guttovms` ativa e o CI verde, com os testes e a demonstração. Se falhar, corrigir antes de seguir.

- [ ] **Passo 3: tornar público**

```bash
gh repo edit guttovms/pode-enviar --visibility public --accept-visibility-change-consequences
gh repo edit guttovms/pode-enviar --add-topic java,spring-boot,postgresql,thymeleaf,testcontainers,cash-on-delivery
```

- [ ] **Passo 4: conferir como visitante**

Abrir `https://github.com/guttovms/pode-enviar` em uma janela anônima, nas aparências clara e escura. As imagens aparecem, os links funcionam e o selo da licença mostra MIT.

- [ ] **Passo 5: encerrar**

Rodar `colima stop`. O banco de desenvolvimento antigo, `naporta-postgres-1`, fica parado e sem uso. Ele só tem pedidos inventados das etapas anteriores, e apagar (`docker rm -v naporta-postgres-1`) depende do OK do Gustavo. Daqui em diante, toda mudança passa por pull request, com o CI verde antes de juntar.

---

## Conferência com o desenho

| Item do desenho | Onde |
|---|---|
| Perfil `demo` com 1.000 pedidos, sempre os mesmos (seção 11) | Tarefa 2 |
| Relógio que avança (seções 4 e 11) | Tarefas 2 e 3 |
| Celular do cliente com o link real (seção 11) | Tarefa 3 |
| Proporções inventadas no README, sem prometer redução (seção 11) | Tarefa 4 |
| README diz que o envio não é único (seção 8) | Tarefa 4 |
| Roda em outra máquina só com o README (seção 1, critério 4) | Tarefa 4 e CI |
| Testes passam no CI (seção 1, critério 3) | Tarefa 6 |
| Revisão antes de publicar (seção 12) | Tarefas 5 e 6 |
| Confirmar o nome (seção 13) | Tarefa 1 |

## Fora desta etapa

Vídeo, hospedagem, canal real de mensagens e limite de tentativas no login.
