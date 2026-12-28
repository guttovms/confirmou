# Na Porta, etapa 2: mensagens e prazos. Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Objetivo:** todo pedido novo gera uma mensagem de confirmação que não se perde. Quem não responde recebe um único lembrete e, no fim do prazo, o pedido vai para a lista da loja, sem apagar a resposta de quem respondeu a tempo.

**Arquitetura:** a mensagem é gravada na mesma transação do pedido, em uma fila no próprio banco. Uma tarefa reserva cada mensagem por 2 minutos, envia fora da transação e anota o resultado. Outra tarefa aplica os prazos, com a mesma trava de linha que protege as mudanças da etapa 1.

**Tecnologia:** a da etapa 1, sem dependência nova. O agendamento usa o `@Scheduled` do Spring.

**Documento de origem:** `docs/superpowers/specs/2026-12-27-naporta-v1-design.md`

---

## Antes de começar

- Trabalhar em `~/dev/naporta`, na branch `feat/messages-and-deadlines`, criada a partir de `main`.
- O repositório continua só no computador. Não há PR nem CI nesta etapa, e a junção com `main` é local e só com o OK do Gustavo.
- **O código deste plano já rodou.** Ele foi escrito em um protótipo descartável, tarefa por tarefa, e copiado de lá por um script. Os resultados esperados são os que apareceram no protótipo.
- Antes de qualquer `./mvnw`: `colima start` e `source .local/env.sh` no mesmo terminal. Rodar a suíte com `caffeinate -i`.
- Os blocos `diff` têm caminho e contexto completos e podem ser aplicados com `git apply`.

## Decisões

- **Fila no banco, sem Kafka nem RabbitMQ.** Pedido e mensagem precisam ser gravados juntos ou não ser gravados. Com uma fila externa, uma queda entre as duas gravações perderia a mensagem, e seria mais um serviço para manter.
- **`message` conhece `order`, e nunca o contrário.** O serviço de pedidos publica o evento `OrderCreated`, e a fila escuta dentro da mesma transação. Se gravar a mensagem falhar, o pedido também não é gravado.
- **Nenhuma transação fica aberta durante o envio.** Um canal lento prenderia conexões do banco. Por isso a mensagem é reservada por 2 minutos, enviada e depois anotada. Se o sistema cair no meio, a reserva vence e outra tentativa acontece.
- **O cliente pode receber a mesma mensagem duas vezes**, se a queda acontecer entre enviar e anotar. O desenho aceita isso: o link é o mesmo, e repetir a resposta não muda o pedido.
- **Intervalos de 1, 2, 4 e 8 minutos** entre as 5 tentativas. São um palpite, como os prazos, e ficam na configuração.
- **O fim do prazo roda antes do lembrete.** Se o sistema ficar desligado por mais de 24 horas, o pedido vence sem um lembrete inútil.
- **Pedido com mensagem pendente é sempre lido com trava.** A primeira versão do protótipo lia sem trava e encerrava o pedido em seguida. O Hibernate reaproveitava a leitura antiga, e a confirmação do cliente se perdeu em 100 de 100 disputas. O teste `neverLosesAnAnswerWhenSendingGivesUp` guarda essa correção.

## Limites desta etapa

- O canal é simulado: só registra o número do pedido. Um canal real precisa desistir em menos de 2 minutos, senão a reserva vence e a mensagem sai repetida.
- O link `/c/{código}` da mensagem responde 404 até a etapa 3, que cria a página do cliente.
- As duas tarefas dividem uma linha de execução. Com o canal simulado isso não pesa. Com um canal real e lento, os prazos esperariam os envios, e será preciso separá-las.
- Pedidos gravados antes desta etapa não têm mensagem e não vencem. Só existem pedidos fictícios no banco local.

## Arquivos

Código em `src/main/java/dev/naporta/`, testes em `src/test/java/dev/naporta/`.

| Arquivo | Responsabilidade |
|---|---|
| `api/ApiErrors` | Passa a dizer quais campos estão errados |
| `StoreProperties` | Nome e endereço público da loja, usados no texto |
| `order/OrderCreated`, `OrderContact` | Aviso de pedido novo e os dados que a mensagem usa |
| `order/OrderService` | Publica o aviso, trava pedido que ainda espera resposta e encerra a espera |
| `message/Message`, `MessageType`, `MessageStatus`, `MessageRepository` | A fila no banco |
| `message/MessageTexts`, `MessageWriter`, `Reminders` | Textos, gravação da confirmação e do lembrete |
| `message/MessageOutbox`, `MessageProperties` | Reserva, nova tentativa e desistência |
| `message/MessageSender`, `Channel`, `Delivery`, `SimulatedChannel` | Envio |
| `deadline/DeadlineJob`, `DeadlineProperties` | Lembrete e fim do prazo |
| `Scheduling` | Quando cada tarefa roda |
| `src/main/resources/db/migration/V2__messages.sql` | Tabela da fila |
| testes: `TestClock`, `RecordingChannel`, `Messages`, `Race` | Relógio que avança sob comando, canal que grava ou falha, leitura da fila e disputa entre duas ações |

---

### Tarefa 1: Dizer à loja quais campos estão errados

Hoje um pedido inválido recebe só "400". A resposta passa a listar o campo e o motivo, sem repetir o valor enviado, que pode ser um dado pessoal. Isto não está no desenho: foi sugerido no fim da etapa 1. É independente do resto e pode ser retirado sem afetar as outras tarefas.

**Arquivos:**
- Mudar: `api/ApiErrors.java`, `application.properties`
- Teste: `api/OrderControllerTest.java`

- [ ] **Passo 1: criar a branch e escrever o teste**

```bash
cd ~/dev/naporta && git checkout main && git checkout -b feat/messages-and-deadlines
```

Em `src/test/java/dev/naporta/api/OrderControllerTest.java`:

````diff
--- a/src/test/java/dev/naporta/api/OrderControllerTest.java
+++ b/src/test/java/dev/naporta/api/OrderControllerTest.java
@@ -136,6 +136,20 @@ class OrderControllerTest extends IntegrationTest {
 				{"decision": "confirmar", "reason": "x\\u0000"}""")).hasStatus(400);
 	}
 
+	@Test
+	void saysWhichFieldsAreWrongWithoutRepeatingThem() {
+		var answer = post("", ORDER.formatted(Orders.number(), 15990)
+			.replace("00900000000", "telefone-da-maria")
+			.replace("00000-000", "cep-da-maria"));
+
+		assertThat(answer).hasStatus(400);
+		assertThat(answer).bodyJson()
+			.extractingPath("$.errors[*].field")
+			.asArray()
+			.containsExactly("address.postalCode", "customerPhone");
+		assertThat(answer).bodyText().contains("deve corresponder").doesNotContain("da-maria");
+	}
+
 	private String create() {
 		var number = Orders.number();
 		assertThat(post("", ORDER.formatted(number, 15990))).hasStatus(201);
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=OrderControllerTest`

Esperado: 1 falha em 17 testes, `saysWhichFieldsAreWrongWithoutRepeatingThem`, porque a resposta ainda não tem `errors`.

- [ ] **Passo 3: implementar**

A ordem mais alta é necessária: sem ela, o tratamento padrão do Spring responde primeiro. O idioma fixo evita que a mensagem mude conforme o cabeçalho de quem chama.

Em `src/main/java/dev/naporta/api/ApiErrors.java`:

````diff
--- a/src/main/java/dev/naporta/api/ApiErrors.java
+++ b/src/main/java/dev/naporta/api/ApiErrors.java
@@ -1,7 +1,12 @@
 package dev.naporta.api;
 
+import java.util.Comparator;
+
+import org.springframework.core.Ordered;
+import org.springframework.core.annotation.Order;
 import org.springframework.http.HttpStatus;
 import org.springframework.http.ProblemDetail;
+import org.springframework.web.bind.MethodArgumentNotValidException;
 import org.springframework.web.bind.annotation.ExceptionHandler;
 import org.springframework.web.bind.annotation.RestControllerAdvice;
 
@@ -10,6 +15,7 @@ import dev.naporta.order.OrderNotFoundException;
 import dev.naporta.order.TransitionDeniedException;
 
 @RestControllerAdvice
+@Order(Ordered.HIGHEST_PRECEDENCE)
 class ApiErrors {
 
 	@ExceptionHandler
@@ -31,4 +37,19 @@ class ApiErrors {
 		return problem;
 	}
 
+	@ExceptionHandler
+	ProblemDetail invalid(MethodArgumentNotValidException exception) {
+		var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Há campos inválidos.");
+		problem.setProperty("errors", exception.getFieldErrors()
+			.stream()
+			.map(error -> new InvalidField(error.getField(), error.getDefaultMessage()))
+			.sorted(Comparator.comparing(InvalidField::field))
+			.toList());
+		return problem;
+	}
+
+	record InvalidField(String field, String message) {
+
+	}
+
 }
````

Em `src/main/resources/application.properties`:

````diff
--- a/src/main/resources/application.properties
+++ b/src/main/resources/application.properties
@@ -8,3 +8,5 @@ spring.config.import=optional:file:.env[.properties]
 naporta.api-key=${NAPORTA_API_KEY:}
 spring.jackson.datatype.enum.fail-on-numbers-for-enums=true
 spring.jackson.deserialization.accept-float-as-int=false
+spring.web.locale=pt_BR
+spring.web.locale-resolver=fixed
````

- [ ] **Passo 4: rodar e ver passar**

Rodar: `./mvnw -q test -Dtest=OrderControllerTest`

Esperado: 17 testes, nenhuma falha.

- [ ] **Passo 5: commit**

```bash
git add -A && git commit -m "Tell the shop which fields are wrong"
```

---

### Tarefa 2: Gravar a mensagem junto com o pedido

**Arquivos:**
- Criar: `V2__messages.sql`, `StoreProperties.java`, `order/OrderContact.java`, `order/OrderCreated.java`, `message/MessageType.java`, `MessageStatus.java`, `Message.java`, `MessageRepository.java`, `MessageTexts.java`, `MessageWriter.java`
- Mudar: `order/OrderService.java`, `application.properties`
- Teste: `message/Messages.java`, `message/MessageWriterTest.java`

- [ ] **Passo 1: escrever os testes**

`Messages` lê a tabela direto por SQL. Assim o teste confere o que foi gravado, sem depender do código testado.

`src/test/java/dev/naporta/message/Messages.java`:

````java
package dev.naporta.message;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;

public record Messages(JdbcClient jdbc) {

	public record Row(String type, String status, int attempts, String text) {

		public String token() {
			return text.substring(text.lastIndexOf('/') + 1);
		}

	}

	public List<Row> of(String orderNumber) {
		return jdbc.sql("""
				select m.type, m.status, m.attempts, m.text
				from messages m join orders o on o.id = m.order_id
				where o.number = ? order by m.id""").param(orderNumber).query(Row.class).list();
	}

	public void clear() {
		jdbc.sql("truncate orders cascade").update();
	}

}
````

`src/test/java/dev/naporta/message/MessageWriterTest.java`:

````java
package dev.naporta.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import dev.naporta.IntegrationTest;
import dev.naporta.order.OrderNotFoundException;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;

class MessageWriterTest extends IntegrationTest {

	@Autowired
	private OrderService orders;

	@Autowired
	private TransactionTemplate transactions;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	@BeforeEach
	void setUp() {
		messages = new Messages(jdbc);
	}

	@Test
	void writesOneConfirmationWithTheOrder() {
		var number = Orders.number();
		orders.create(Orders.order(number));
		orders.create(Orders.order(number));

		assertThat(messages.of(number)).singleElement().satisfies(message -> {
			assertThat(message.type()).isEqualTo("CONFIRMACAO");
			assertThat(message.status()).isEqualTo("PENDENTE");
			assertThat(message.text()).contains("Maria", "Loja Exemplo", number, "R$ 159,90",
					"http://localhost:8080/c/");
		});
	}

	@Test
	void sendsALinkThatConfirmsTheOrder() {
		var number = Orders.number();
		orders.create(Orders.order(number));

		orders.confirmByCustomer(messages.of(number).getFirst().token());

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	@Test
	void keepsNeitherWhenTheTransactionFails() {
		var number = Orders.number();
		transactions.executeWithoutResult(tx -> {
			orders.create(Orders.order(number));
			assertThat(messages.of(number)).hasSize(1);
			tx.setRollbackOnly();
		});

		assertThatThrownBy(() -> orders.view(number)).isInstanceOf(OrderNotFoundException.class);
		assertThat(messages.of(number)).isEmpty();
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=MessageWriterTest`

Esperado: 3 erros, porque a tabela `messages` não existe.

- [ ] **Passo 3: criar a tabela**

O banco garante duas regras sozinho: no máximo uma mensagem de cada tipo por pedido, e hora de envio só em mensagem enviada.

`src/main/resources/db/migration/V2__messages.sql`:

````sql
create table messages (
    id bigint generated by default as identity primary key,
    order_id bigint not null references orders (id),
    type text not null check (type in ('CONFIRMACAO', 'LEMBRETE')),
    text text not null,
    status text not null check (status in ('PENDENTE', 'ENVIADA', 'FALHOU', 'DESCARTADA')),
    attempts integer not null check (attempts >= 0),
    next_attempt_at timestamptz not null,
    created_at timestamptz not null,
    sent_at timestamptz,
    unique (order_id, type),
    check ((status = 'ENVIADA') = (sent_at is not null))
);

create index messages_due on messages (next_attempt_at) where status = 'PENDENTE';
````

- [ ] **Passo 4: avisar que o pedido foi criado**

`src/main/java/dev/naporta/order/OrderContact.java`:

````java
package dev.naporta.order;

public record OrderContact(Long id, String number, String customerName, String customerPhone, long totalCents,
		String token) {

}
````

`src/main/java/dev/naporta/order/OrderCreated.java`:

````java
package dev.naporta.order;

public record OrderCreated(OrderContact order) {

}
````

Em `src/main/java/dev/naporta/order/OrderService.java`:

````diff
--- a/src/main/java/dev/naporta/order/OrderService.java
+++ b/src/main/java/dev/naporta/order/OrderService.java
@@ -8,6 +8,7 @@ import java.util.Base64;
 import java.util.HexFormat;
 import java.util.Optional;
 
+import org.springframework.context.ApplicationEventPublisher;
 import org.springframework.dao.DataIntegrityViolationException;
 import org.springframework.stereotype.Service;
 import org.springframework.transaction.annotation.Isolation;
@@ -23,6 +24,8 @@ public class OrderService {
 
 	private final OrderEventRepository events;
 
+	private final ApplicationEventPublisher publisher;
+
 	private final TransactionTemplate transactions;
 
 	private final JsonMapper json;
@@ -31,10 +34,11 @@ public class OrderService {
 
 	private final SecureRandom random = new SecureRandom();
 
-	OrderService(OrderRepository orders, OrderEventRepository events, TransactionTemplate transactions, JsonMapper json,
-			Clock clock) {
+	OrderService(OrderRepository orders, OrderEventRepository events, ApplicationEventPublisher publisher,
+			TransactionTemplate transactions, JsonMapper json, Clock clock) {
 		this.orders = orders;
 		this.events = events;
+		this.publisher = publisher;
 		this.transactions = transactions;
 		this.json = json;
 		this.clock = clock;
@@ -135,9 +139,15 @@ public class OrderService {
 		var now = clock.instant();
 		var order = orders.saveAndFlush(new StoreOrder(request, hash, randomToken(), now));
 		events.save(new OrderEvent(order.id(), null, order.status(), Actor.LOJA, null, now));
+		publisher.publishEvent(new OrderCreated(toContact(order)));
 		return new CreateResult(toView(order), true);
 	}
 
+	private OrderContact toContact(StoreOrder order) {
+		return new OrderContact(order.id(), order.number(), order.customerName(), order.customerPhone(),
+				order.totalCents(), order.token());
+	}
+
 	private OrderView toView(StoreOrder order) {
 		var history = events.findByOrderIdOrderById(order.id()).stream().map(OrderEvent::toChange).toList();
 		return new OrderView(order.number(), order.status(), order.returnReason(), order.customerName(),
````

- [ ] **Passo 5: criar a fila e o texto**

`MANDATORY` faz a gravação falhar se alguém a chamar fora da transação do pedido.

`src/main/java/dev/naporta/StoreProperties.java`:

````java
package dev.naporta;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Validated
@ConfigurationProperties("naporta.store")
public record StoreProperties(@NotBlank String name,
		@NotBlank @Pattern(regexp = "https?://.*[^/]") String publicUrl) {

}
````

`src/main/java/dev/naporta/message/MessageType.java`:

````java
package dev.naporta.message;

enum MessageType {

	CONFIRMACAO, LEMBRETE

}
````

`src/main/java/dev/naporta/message/MessageStatus.java`:

````java
package dev.naporta.message;

enum MessageStatus {

	PENDENTE, ENVIADA, FALHOU, DESCARTADA

}
````

`src/main/java/dev/naporta/message/Message.java`:

````java
package dev.naporta.message;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "messages")
class Message {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	@Enumerated(EnumType.STRING)
	private MessageType type;

	private String text;

	@Enumerated(EnumType.STRING)
	private MessageStatus status;

	private int attempts;

	private Instant nextAttemptAt;

	private Instant createdAt;

	private Instant sentAt;

	protected Message() {
	}

	Message(Long orderId, MessageType type, String text, Instant now) {
		this.orderId = orderId;
		this.type = type;
		this.text = text;
		this.status = MessageStatus.PENDENTE;
		this.nextAttemptAt = now;
		this.createdAt = now;
	}

}
````

`src/main/java/dev/naporta/message/MessageRepository.java`:

````java
package dev.naporta.message;

import org.springframework.data.jpa.repository.JpaRepository;

interface MessageRepository extends JpaRepository<Message, Long> {

}
````

`src/main/java/dev/naporta/message/MessageTexts.java`:

````java
package dev.naporta.message;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

import org.springframework.stereotype.Component;

import dev.naporta.StoreProperties;
import dev.naporta.order.OrderContact;

@Component
class MessageTexts {

	private static final Locale BRAZIL = Locale.of("pt", "BR");

	private final StoreProperties store;

	MessageTexts(StoreProperties store) {
		this.store = store;
	}

	String confirmation(OrderContact order) {
		return "Olá, %s! Aqui é a %s. Recebemos o pedido %s, de %s, para pagar na entrega. Confirme, corrija o endereço ou cancele: %s"
			.formatted(order.customerName(), store.name(), order.number(), money(order.totalCents()), link(order));
	}

	private String link(OrderContact order) {
		return store.publicUrl() + "/c/" + order.token();
	}

	private static String money(long cents) {
		return NumberFormat.getCurrencyInstance(BRAZIL).format(BigDecimal.valueOf(cents, 2)).replace('\u00a0', ' ');
	}

}
````

`src/main/java/dev/naporta/message/MessageWriter.java`:

````java
package dev.naporta.message;

import java.time.Clock;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.naporta.order.OrderCreated;

@Component
class MessageWriter {

	private final MessageRepository messages;

	private final MessageTexts texts;

	private final Clock clock;

	MessageWriter(MessageRepository messages, MessageTexts texts, Clock clock) {
		this.messages = messages;
		this.texts = texts;
		this.clock = clock;
	}

	@EventListener
	@Transactional(propagation = Propagation.MANDATORY)
	void writeConfirmation(OrderCreated event) {
		var order = event.order();
		messages.save(new Message(order.id(), MessageType.CONFIRMACAO, texts.confirmation(order), clock.instant()));
	}

}
````

Em `src/main/resources/application.properties`:

````diff
--- a/src/main/resources/application.properties
+++ b/src/main/resources/application.properties
@@ -10,3 +10,5 @@ spring.jackson.datatype.enum.fail-on-numbers-for-enums=true
 spring.jackson.deserialization.accept-float-as-int=false
 spring.web.locale=pt_BR
 spring.web.locale-resolver=fixed
+naporta.store.name=Loja Exemplo
+naporta.store.public-url=http://localhost:8080
````

- [ ] **Passo 6: rodar e ver passar**

Rodar: `./mvnw -q test -Dtest='!OrderConcurrencyTest'`

Esperado: 40 testes, nenhuma falha.

- [ ] **Passo 7: commit**

```bash
git add -A && git commit -m "Write the confirmation message together with the order"
```

---

### Tarefa 3: Enviar, tentar de novo e sobreviver a uma queda

**Arquivos:**
- Criar: `message/Channel.java`, `Delivery.java`, `SimulatedChannel.java`, `MessageProperties.java`, `MessageOutbox.java`, `MessageSender.java`
- Mudar: `message/Message.java`, `message/MessageRepository.java`, `order/OrderRepository.java`, `order/OrderService.java`, `application.properties`
- Teste: `TestClock.java`, `message/RecordingChannel.java`, `message/MessageSenderTest.java`, `IntegrationTest.java`, `NaportaApplicationTests.java`

- [ ] **Passo 1: criar o relógio e o canal dos testes**

`src/test/java/dev/naporta/TestClock.java`:

````java
package dev.naporta;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.springframework.context.annotation.Primary;

@Primary
public class TestClock extends Clock {

	private volatile Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

	public void advance(Duration duration) {
		now = now.plus(duration);
	}

	@Override
	public Instant instant() {
		return now;
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		throw new UnsupportedOperationException();
	}

}
````

`src/test/java/dev/naporta/message/RecordingChannel.java`:

````java
package dev.naporta.message;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.annotation.Primary;

@Primary
public class RecordingChannel implements Channel {

	private final List<Delivery> sent = new CopyOnWriteArrayList<>();

	private volatile boolean down;

	@Override
	public void send(Delivery delivery) {
		if (down) {
			throw new IllegalStateException("could not reach " + delivery.phone());
		}
		sent.add(delivery);
	}

	List<Delivery> sent() {
		return List.copyOf(sent);
	}

	public void goDown() {
		down = true;
	}

	public void reset() {
		down = false;
		sent.clear();
	}

}
````

Em `src/test/java/dev/naporta/IntegrationTest.java`:

````diff
--- a/src/test/java/dev/naporta/IntegrationTest.java
+++ b/src/test/java/dev/naporta/IntegrationTest.java
@@ -4,9 +4,11 @@ import org.springframework.boot.test.context.SpringBootTest;
 import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
 import org.springframework.context.annotation.Import;
 
+import dev.naporta.message.RecordingChannel;
+
 @SpringBootTest(properties = "naporta.api-key=" + IntegrationTest.API_KEY)
 @AutoConfigureMockMvc
-@Import(TestcontainersConfiguration.class)
+@Import({ TestcontainersConfiguration.class, TestClock.class, RecordingChannel.class })
 public abstract class IntegrationTest {
 
 	protected static final String API_KEY = "test-key-test-key-test-key-test-key";
````

`NaportaApplicationTests` confere o relógio verdadeiro, então pede por ele pelo nome.

Em `src/test/java/dev/naporta/NaportaApplicationTests.java`:

````diff
--- a/src/test/java/dev/naporta/NaportaApplicationTests.java
+++ b/src/test/java/dev/naporta/NaportaApplicationTests.java
@@ -7,10 +7,12 @@ import java.time.Instant;
 
 import org.junit.jupiter.api.Test;
 import org.springframework.beans.factory.annotation.Autowired;
+import org.springframework.beans.factory.annotation.Qualifier;
 
 class NaportaApplicationTests extends IntegrationTest {
 
 	@Autowired
+	@Qualifier("clock")
 	private Clock clock;
 
 	@Test
````

- [ ] **Passo 2: escrever os testes**

As quedas são simuladas chamando `claimNext` sem o passo seguinte, que é o que sobra no banco quando o processo morre.

`src/test/java/dev/naporta/message/MessageSenderTest.java`:

````java
package dev.naporta.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.naporta.IntegrationTest;
import dev.naporta.TestClock;
import dev.naporta.order.Actor;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;

@ExtendWith(OutputCaptureExtension.class)
class MessageSenderTest extends IntegrationTest {

	@Autowired
	private MessageSender sender;

	@Autowired
	private MessageOutbox outbox;

	@Autowired
	private RecordingChannel channel;

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	private String number;

	@BeforeEach
	void createOrder() {
		messages = new Messages(jdbc);
		messages.clear();
		channel.reset();
		number = Orders.number();
		orders.create(Orders.order(number));
	}

	@Test
	void sendsEachMessageOnce() {
		sender.sendDue();
		sender.sendDue();

		assertThat(channel.sent()).singleElement().satisfies(delivery -> {
			assertThat(delivery.phone()).isEqualTo("00900000000");
			assertThat(delivery.text()).isEqualTo(message().text());
		});
		assertThat(message().status()).isEqualTo("ENVIADA");
	}

	@Test
	void waitsLongerAfterEachFailureAndThenGivesUp() {
		channel.goDown();
		sender.sendDue();
		assertThat(message().attempts()).isEqualTo(1);

		var attempts = 1;
		for (var minutes : List.of(1, 2, 4, 8)) {
			assertThat(orders.view(number).status()).isEqualTo(OrderStatus.AGUARDANDO);
			clock.advance(Duration.ofMinutes(minutes).minusSeconds(1));
			sender.sendDue();
			assertThat(message().attempts()).isEqualTo(attempts);
			clock.advance(Duration.ofSeconds(1));
			sender.sendDue();
			assertThat(message().attempts()).isEqualTo(++attempts);
		}

		assertThat(message().status()).isEqualTo("FALHOU");
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
		assertThat(orders.view(number).history().getLast()).satisfies(change -> {
			assertThat(change.actor()).isEqualTo(Actor.RELOGIO);
			assertThat(change.detail()).isEqualTo("Mensagem de confirmação não entregue");
		});
	}

	@Test
	void sendsAfterTheChannelComesBack() {
		channel.goDown();
		sender.sendDue();
		channel.reset();
		clock.advance(Duration.ofMinutes(1));
		sender.sendDue();

		assertThat(channel.sent()).hasSize(1);
		assertThat(message().status()).isEqualTo("ENVIADA");
	}

	@Test
	void discardsTheMessageOfAnAnsweredOrder() {
		orders.confirmByShop(number, "Confirmou por telefone");
		sender.sendDue();

		assertThat(channel.sent()).isEmpty();
		assertThat(message().status()).isEqualTo("DESCARTADA");
	}

	@Test
	void sendsAfterACrashBeforeSending() {
		outbox.claimNext();
		sender.sendDue();
		assertThat(channel.sent()).isEmpty();

		clock.advance(MessageOutbox.LEASE);
		sender.sendDue();
		assertThat(channel.sent()).hasSize(1);
	}

	@Test
	void mayRepeatTheSameMessageAfterACrashBeforeRecording() {
		channel.send(outbox.claimNext().orElseThrow());

		clock.advance(MessageOutbox.LEASE);
		sender.sendDue();
		assertThat(channel.sent()).extracting(Delivery::text).containsExactly(message().text(), message().text());
	}

	@Test
	void givesUpWhenEveryAttemptCrashes() {
		for (var attempt = 1; attempt <= 5; attempt++) {
			assertThat(outbox.claimNext()).isPresent();
			clock.advance(MessageOutbox.LEASE);
		}
		sender.sendDue();

		assertThat(channel.sent()).isEmpty();
		assertThat(message().status()).isEqualTo("FALHOU");
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
	}

	@Test
	void ignoresALateFailureFromAnExpiredAttempt() {
		var late = outbox.claimNext().orElseThrow();
		clock.advance(MessageOutbox.LEASE);
		outbox.claimNext();
		outbox.failed(late);

		sender.sendDue();
		assertThat(channel.sent()).isEmpty();
	}

	@Test
	void logsFailuresWithoutPersonalData(CapturedOutput output) {
		channel.goDown();
		sender.sendDue();

		assertThat(output).contains(number).doesNotContain("00900000000", "Maria", message().token());
	}

	private Messages.Row message() {
		return messages.of(number).getFirst();
	}

}
````

- [ ] **Passo 3: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=MessageSenderTest`

Esperado: erro de compilação, porque `Channel`, `Delivery`, `MessageOutbox` e `MessageSender` não existem.

- [ ] **Passo 4: criar o canal**

`src/main/java/dev/naporta/message/Channel.java`:

````java
package dev.naporta.message;

interface Channel {

	void send(Delivery delivery);

}
````

`src/main/java/dev/naporta/message/Delivery.java`:

````java
package dev.naporta.message;

record Delivery(Long messageId, int attempt, String orderNumber, String phone, String text) {

}
````

`src/main/java/dev/naporta/message/SimulatedChannel.java`:

````java
package dev.naporta.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class SimulatedChannel implements Channel {

	private static final Logger log = LoggerFactory.getLogger(SimulatedChannel.class);

	@Override
	public void send(Delivery delivery) {
		log.info("simulated message for order {}", delivery.orderNumber());
	}

}
````

- [ ] **Passo 5: travar e encerrar a espera no serviço de pedidos**

Em `src/main/java/dev/naporta/order/OrderRepository.java`:

````diff
--- a/src/main/java/dev/naporta/order/OrderRepository.java
+++ b/src/main/java/dev/naporta/order/OrderRepository.java
@@ -11,6 +11,9 @@ interface OrderRepository extends JpaRepository<StoreOrder, Long> {
 
 	Optional<StoreOrder> findByNumber(String number);
 
+	@Lock(LockModeType.PESSIMISTIC_WRITE)
+	Optional<StoreOrder> findForChangeById(Long id);
+
 	@Lock(LockModeType.PESSIMISTIC_WRITE)
 	Optional<StoreOrder> findForChangeByNumber(String number);
 
````

Em `src/main/java/dev/naporta/order/OrderService.java`:

````diff
--- a/src/main/java/dev/naporta/order/OrderService.java
+++ b/src/main/java/dev/naporta/order/OrderService.java
@@ -12,6 +12,7 @@ import org.springframework.context.ApplicationEventPublisher;
 import org.springframework.dao.DataIntegrityViolationException;
 import org.springframework.stereotype.Service;
 import org.springframework.transaction.annotation.Isolation;
+import org.springframework.transaction.annotation.Propagation;
 import org.springframework.transaction.annotation.Transactional;
 import org.springframework.transaction.support.TransactionTemplate;
 
@@ -105,6 +106,22 @@ public class OrderService {
 		return toView(change(byNumber(number), result, reason, Actor.LOJA, null));
 	}
 
+	@Transactional(propagation = Propagation.MANDATORY)
+	public Optional<OrderContact> lockWaiting(Long id) {
+		return orders.findForChangeById(id).filter(OrderService::isWaiting).map(this::toContact);
+	}
+
+	@Transactional
+	public void expire(Long id, String reason) {
+		orders.findForChangeById(id)
+			.filter(OrderService::isWaiting)
+			.ifPresent(order -> change(order, OrderStatus.SEM_RESPOSTA, null, Actor.RELOGIO, reason));
+	}
+
+	private static boolean isWaiting(StoreOrder order) {
+		return order.status() == OrderStatus.AGUARDANDO;
+	}
+
 	private StoreOrder byNumber(String number) {
 		return orders.findForChangeByNumber(number).orElseThrow(OrderNotFoundException::new);
 	}
````

- [ ] **Passo 6: criar a reserva, a nova tentativa e o envio**

`for update skip locked` faz um segundo processo pular a mensagem que o primeiro está reservando, em vez de esperar por ela.

Em `src/main/java/dev/naporta/message/Message.java`:

````diff
--- a/src/main/java/dev/naporta/message/Message.java
+++ b/src/main/java/dev/naporta/message/Message.java
@@ -48,4 +48,50 @@ class Message {
 		this.createdAt = now;
 	}
 
+	void claimUntil(Instant leaseEnd) {
+		this.attempts++;
+		this.nextAttemptAt = leaseEnd;
+	}
+
+	void retryAt(Instant nextAttemptAt) {
+		this.nextAttemptAt = nextAttemptAt;
+	}
+
+	void markSent(Instant now) {
+		this.status = MessageStatus.ENVIADA;
+		this.sentAt = now;
+	}
+
+	void markFailed() {
+		this.status = MessageStatus.FALHOU;
+	}
+
+	void discard() {
+		this.status = MessageStatus.DESCARTADA;
+	}
+
+	boolean isPending() {
+		return status == MessageStatus.PENDENTE;
+	}
+
+	Long id() {
+		return id;
+	}
+
+	Long orderId() {
+		return orderId;
+	}
+
+	MessageType type() {
+		return type;
+	}
+
+	String text() {
+		return text;
+	}
+
+	int attempts() {
+		return attempts;
+	}
+
 }
````

Em `src/main/java/dev/naporta/message/MessageRepository.java`:

````diff
--- a/src/main/java/dev/naporta/message/MessageRepository.java
+++ b/src/main/java/dev/naporta/message/MessageRepository.java
@@ -1,7 +1,25 @@
 package dev.naporta.message;
 
+import java.time.Instant;
+import java.util.Optional;
+
 import org.springframework.data.jpa.repository.JpaRepository;
+import org.springframework.data.jpa.repository.Lock;
+import org.springframework.data.jpa.repository.NativeQuery;
+
+import jakarta.persistence.LockModeType;
 
 interface MessageRepository extends JpaRepository<Message, Long> {
 
+	@NativeQuery("""
+			select * from messages
+			where status = 'PENDENTE' and next_attempt_at <= :now
+			order by next_attempt_at, id
+			limit 1
+			for update skip locked""")
+	Optional<Message> lockNextDue(Instant now);
+
+	@Lock(LockModeType.PESSIMISTIC_WRITE)
+	Optional<Message> findForChangeById(Long id);
+
 }
````

`src/main/java/dev/naporta/message/MessageProperties.java`:

````java
package dev.naporta.message;

import java.time.Duration;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("naporta.messages")
record MessageProperties(@Min(1) @Max(10) int maxAttempts, @NotNull @DurationMin(seconds = 1) Duration retryDelay) {

	Duration delayAfter(int attempt) {
		return retryDelay.multipliedBy(1L << (attempt - 1));
	}

}
````

`src/main/java/dev/naporta/message/MessageOutbox.java`:

````java
package dev.naporta.message;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.naporta.order.OrderService;

@Component
class MessageOutbox {

	static final Duration LEASE = Duration.ofMinutes(2);

	private final MessageRepository messages;

	private final OrderService orders;

	private final MessageProperties properties;

	private final Clock clock;

	MessageOutbox(MessageRepository messages, OrderService orders, MessageProperties properties, Clock clock) {
		this.messages = messages;
		this.orders = orders;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional
	Optional<Delivery> claimNext() {
		var now = clock.instant();
		for (var due = messages.lockNextDue(now); due.isPresent(); due = messages.lockNextDue(now)) {
			var message = due.get();
			var order = orders.lockWaiting(message.orderId());
			if (order.isEmpty()) {
				message.discard();
			}
			else if (message.attempts() >= properties.maxAttempts()) {
				giveUp(message);
			}
			else {
				message.claimUntil(now.plus(LEASE));
				return Optional.of(new Delivery(message.id(), message.attempts(), order.get().number(),
						order.get().customerPhone(), message.text()));
			}
			messages.flush();
		}
		return Optional.empty();
	}

	@Transactional
	void sent(Delivery delivery) {
		messages.findForChangeById(delivery.messageId())
			.filter(Message::isPending)
			.ifPresent(message -> message.markSent(clock.instant()));
	}

	@Transactional
	void failed(Delivery delivery) {
		messages.findForChangeById(delivery.messageId())
			.filter(message -> message.isPending() && message.attempts() == delivery.attempt())
			.ifPresent(message -> {
				if (message.attempts() >= properties.maxAttempts()) {
					giveUp(message);
				}
				else {
					message.retryAt(clock.instant().plus(properties.delayAfter(message.attempts())));
				}
			});
	}

	private void giveUp(Message message) {
		message.markFailed();
		if (message.type() == MessageType.CONFIRMACAO) {
			orders.expire(message.orderId(), "Mensagem de confirmação não entregue");
		}
	}

}
````

O registro de falha leva só o tipo do erro. O texto da exceção de um canal costuma trazer o telefone.

`src/main/java/dev/naporta/message/MessageSender.java`:

````java
package dev.naporta.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class MessageSender {

	private static final Logger log = LoggerFactory.getLogger(MessageSender.class);

	private final MessageOutbox outbox;

	private final Channel channel;

	MessageSender(MessageOutbox outbox, Channel channel) {
		this.outbox = outbox;
		this.channel = channel;
	}

	public void sendDue() {
		for (var next = outbox.claimNext(); next.isPresent(); next = outbox.claimNext()) {
			deliver(next.get());
		}
	}

	private void deliver(Delivery delivery) {
		try {
			channel.send(delivery);
		}
		catch (RuntimeException exception) {
			log.warn("message for order {} failed on attempt {}: {}", delivery.orderNumber(), delivery.attempt(),
					exception.getClass().getSimpleName());
			outbox.failed(delivery);
			return;
		}
		outbox.sent(delivery);
	}

}
````

Em `src/main/resources/application.properties`:

````diff
--- a/src/main/resources/application.properties
+++ b/src/main/resources/application.properties
@@ -12,3 +12,5 @@ spring.web.locale=pt_BR
 spring.web.locale-resolver=fixed
 naporta.store.name=Loja Exemplo
 naporta.store.public-url=http://localhost:8080
+naporta.messages.max-attempts=5
+naporta.messages.retry-delay=1m
````

- [ ] **Passo 7: rodar e ver passar**

Rodar: `./mvnw -q test -Dtest='!OrderConcurrencyTest'`

Esperado: 49 testes, nenhuma falha.

- [ ] **Passo 8: commit**

```bash
git add -A && git commit -m "Send messages with retries and survive a crash in between"
```

---

### Tarefa 4: Lembrete e fim do prazo

**Arquivos:**
- Criar: `deadline/DeadlineProperties.java`, `deadline/DeadlineJob.java`, `message/Reminders.java`
- Mudar: `message/MessageRepository.java`, `message/MessageTexts.java`, `application.properties`
- Teste: `deadline/DeadlineJobTest.java`, `deadline/DeadlinePropertiesTest.java`

- [ ] **Passo 1: escrever os testes**

`src/test/java/dev/naporta/deadline/DeadlineJobTest.java`:

````java
package dev.naporta.deadline;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.naporta.IntegrationTest;
import dev.naporta.TestClock;
import dev.naporta.message.MessageSender;
import dev.naporta.message.Messages;
import dev.naporta.message.RecordingChannel;
import dev.naporta.order.Actor;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;

class DeadlineJobTest extends IntegrationTest {

	@Autowired
	private DeadlineJob job;

	@Autowired
	private MessageSender sender;

	@Autowired
	private RecordingChannel channel;

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	private String number;

	@BeforeEach
	void createOrder() {
		messages = new Messages(jdbc);
		messages.clear();
		channel.reset();
		number = Orders.number();
		orders.create(Orders.order(number));
	}

	@Test
	void remindsOnceFourHoursAfterSending() {
		sender.sendDue();
		clock.advance(Duration.ofHours(4).minusSeconds(1));
		job.apply();
		assertThat(messages.of(number)).hasSize(1);

		clock.advance(Duration.ofSeconds(1));
		job.apply();
		job.apply();
		sender.sendDue();

		assertThat(messages.of(number)).hasSize(2);
		assertThat(messages.of(number).getLast()).satisfies(reminder -> {
			assertThat(reminder.type()).isEqualTo("LEMBRETE");
			assertThat(reminder.status()).isEqualTo("ENVIADA");
			assertThat(reminder.token()).isEqualTo(messages.of(number).getFirst().token());
		});
	}

	@Test
	void expiresTwentyFourHoursAfterSendingNotAfterCreating() {
		clock.advance(Duration.ofHours(3));
		sender.sendDue();
		clock.advance(Duration.ofHours(24).minusSeconds(1));
		job.apply();
		assertThat(status()).isEqualTo(OrderStatus.AGUARDANDO);

		clock.advance(Duration.ofSeconds(1));
		job.apply();
		assertThat(status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
		assertThat(orders.view(number).history().getLast()).satisfies(change -> {
			assertThat(change.actor()).isEqualTo(Actor.RELOGIO);
			assertThat(change.detail()).isEqualTo("Prazo de resposta vencido");
		});
	}

	@Test
	void neverExpiresAnOrderWhoseMessageWasNotSent() {
		clock.advance(Duration.ofDays(3));
		job.apply();

		assertThat(status()).isEqualTo(OrderStatus.AGUARDANDO);
		assertThat(messages.of(number)).hasSize(1);
	}

	@Test
	void acceptsAnAnswerAfterTheDeadline() {
		sender.sendDue();
		clock.advance(Duration.ofHours(24));
		job.apply();
		orders.confirmByCustomer(messages.of(number).getFirst().token());

		assertThat(status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	@Test
	void leavesAnsweredOrdersAlone() {
		sender.sendDue();
		orders.confirmByCustomer(messages.of(number).getFirst().token());
		clock.advance(Duration.ofHours(24));
		job.apply();

		assertThat(status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(messages.of(number)).hasSize(1);
	}

	@Test
	void expiresWithoutReminderWhenTheSystemWasOff() {
		sender.sendDue();
		clock.advance(Duration.ofHours(30));
		job.apply();

		assertThat(status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
		assertThat(messages.of(number)).hasSize(1);
	}

	@Test
	void discardsTheReminderWhenTheAnswerComesFirst() {
		remind();
		orders.confirmByCustomer(messages.of(number).getFirst().token());
		sender.sendDue();

		assertThat(messages.of(number).getLast().status()).isEqualTo("DESCARTADA");
	}

	@Test
	void keepsTheDeadlineWhenTheReminderFails() {
		remind();
		channel.goDown();
		for (var attempt = 1; attempt <= 5; attempt++) {
			sender.sendDue();
			clock.advance(Duration.ofMinutes(10));
		}

		assertThat(messages.of(number).getLast().status()).isEqualTo("FALHOU");
		assertThat(status()).isEqualTo(OrderStatus.AGUARDANDO);
		clock.advance(Duration.ofHours(20));
		job.apply();
		assertThat(status()).isEqualTo(OrderStatus.SEM_RESPOSTA);
	}

	private void remind() {
		sender.sendDue();
		clock.advance(Duration.ofHours(4));
		job.apply();
	}

	private OrderStatus status() {
		return orders.view(number).status();
	}

}
````

`src/test/java/dev/naporta/deadline/DeadlinePropertiesTest.java`:

````java
package dev.naporta.deadline;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class DeadlinePropertiesTest {

	private final ApplicationContextRunner app = new ApplicationContextRunner().withUserConfiguration(Settings.class)
		.withPropertyValues("naporta.deadlines.expire-after=24h");

	@Test
	void startsWhenTheReminderComesFirst() {
		app.withPropertyValues("naporta.deadlines.reminder-after=4h")
			.run(context -> assertThat(context).hasNotFailed());
	}

	@Test
	void refusesToStartWhenTheReminderIsNotBeforeTheDeadline() {
		app.withPropertyValues("naporta.deadlines.reminder-after=24h")
			.run(context -> assertThat(context).getFailure()
				.rootCause()
				.hasMessageContaining("o lembrete deve vir antes do fim do prazo"));
	}

	@EnableConfigurationProperties(DeadlineProperties.class)
	static class Settings {

	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest='DeadlineJobTest,DeadlinePropertiesTest'`

Esperado: erro de compilação, porque `DeadlineJob` e `DeadlineProperties` não existem.

- [ ] **Passo 3: criar o lembrete**

As buscas só apontam candidatos. Quem decide é `write`, que trava o pedido e confere de novo se ele ainda espera resposta e se ainda não tem lembrete.

Em `src/main/java/dev/naporta/message/MessageTexts.java`:

````diff
--- a/src/main/java/dev/naporta/message/MessageTexts.java
+++ b/src/main/java/dev/naporta/message/MessageTexts.java
@@ -25,6 +25,11 @@ class MessageTexts {
 			.formatted(order.customerName(), store.name(), order.number(), money(order.totalCents()), link(order));
 	}
 
+	String reminder(OrderContact order) {
+		return "%s, o pedido %s da %s ainda espera sua resposta. Ele só é enviado depois de confirmado: %s"
+			.formatted(order.customerName(), order.number(), store.name(), link(order));
+	}
+
 	private String link(OrderContact order) {
 		return store.publicUrl() + "/c/" + order.token();
 	}
````

Em `src/main/java/dev/naporta/message/MessageRepository.java`:

````diff
--- a/src/main/java/dev/naporta/message/MessageRepository.java
+++ b/src/main/java/dev/naporta/message/MessageRepository.java
@@ -1,6 +1,7 @@
 package dev.naporta.message;
 
 import java.time.Instant;
+import java.util.List;
 import java.util.Optional;
 
 import org.springframework.data.jpa.repository.JpaRepository;
@@ -22,4 +23,19 @@ interface MessageRepository extends JpaRepository<Message, Long> {
 	@Lock(LockModeType.PESSIMISTIC_WRITE)
 	Optional<Message> findForChangeById(Long id);
 
+	boolean existsByOrderIdAndType(Long orderId, MessageType type);
+
+	@NativeQuery("""
+			select m.order_id from messages m join orders o on o.id = m.order_id
+			where m.type = 'CONFIRMACAO' and m.sent_at <= :limit and o.status = 'AGUARDANDO'
+			order by m.sent_at""")
+	List<Long> findUnansweredSince(Instant limit);
+
+	@NativeQuery("""
+			select m.order_id from messages m join orders o on o.id = m.order_id
+			where m.type = 'CONFIRMACAO' and m.sent_at <= :limit and o.status = 'AGUARDANDO'
+			and not exists (select 1 from messages r where r.order_id = m.order_id and r.type = 'LEMBRETE')
+			order by m.sent_at""")
+	List<Long> findUnremindedSince(Instant limit);
+
 }
````

`src/main/java/dev/naporta/message/Reminders.java`:

````java
package dev.naporta.message;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.naporta.order.OrderService;

@Component
public class Reminders {

	private final MessageRepository messages;

	private final MessageTexts texts;

	private final OrderService orders;

	private final Clock clock;

	Reminders(MessageRepository messages, MessageTexts texts, OrderService orders, Clock clock) {
		this.messages = messages;
		this.texts = texts;
		this.orders = orders;
		this.clock = clock;
	}

	public List<Long> unansweredSince(Instant limit) {
		return messages.findUnansweredSince(limit);
	}

	public List<Long> unremindedSince(Instant limit) {
		return messages.findUnremindedSince(limit);
	}

	@Transactional
	public void write(Long orderId) {
		orders.lockWaiting(orderId)
			.filter(order -> !messages.existsByOrderIdAndType(orderId, MessageType.LEMBRETE))
			.ifPresent(order -> messages
				.save(new Message(orderId, MessageType.LEMBRETE, texts.reminder(order), clock.instant())));
	}

}
````

- [ ] **Passo 4: criar os prazos**

A aplicação não inicia se o lembrete não vier antes do fim do prazo.

`src/main/java/dev/naporta/deadline/DeadlineProperties.java`:

````java
package dev.naporta.deadline;

import java.time.Duration;

import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

@Validated
@ConfigurationProperties("naporta.deadlines")
record DeadlineProperties(@NotNull @DurationMin(seconds = 1) Duration reminderAfter, @NotNull Duration expireAfter) {

	@AssertTrue(message = "o lembrete deve vir antes do fim do prazo")
	public boolean isReminderBeforeExpiry() {
		return reminderAfter == null || expireAfter == null || reminderAfter.compareTo(expireAfter) < 0;
	}

}
````

`src/main/java/dev/naporta/deadline/DeadlineJob.java`:

````java
package dev.naporta.deadline;

import java.time.Clock;

import org.springframework.stereotype.Component;

import dev.naporta.message.Reminders;
import dev.naporta.order.OrderService;

@Component
public class DeadlineJob {

	private final Reminders reminders;

	private final OrderService orders;

	private final DeadlineProperties properties;

	private final Clock clock;

	DeadlineJob(Reminders reminders, OrderService orders, DeadlineProperties properties, Clock clock) {
		this.reminders = reminders;
		this.orders = orders;
		this.properties = properties;
		this.clock = clock;
	}

	public void apply() {
		var now = clock.instant();
		for (var id : reminders.unansweredSince(now.minus(properties.expireAfter()))) {
			orders.expire(id, "Prazo de resposta vencido");
		}
		for (var id : reminders.unremindedSince(now.minus(properties.reminderAfter()))) {
			reminders.write(id);
		}
	}

}
````

Em `src/main/resources/application.properties`:

````diff
--- a/src/main/resources/application.properties
+++ b/src/main/resources/application.properties
@@ -14,3 +14,5 @@ naporta.store.name=Loja Exemplo
 naporta.store.public-url=http://localhost:8080
 naporta.messages.max-attempts=5
 naporta.messages.retry-delay=1m
+naporta.deadlines.reminder-after=4h
+naporta.deadlines.expire-after=24h
````

- [ ] **Passo 5: rodar e ver passar**

Rodar: `./mvnw -q test -Dtest='!OrderConcurrencyTest'`

Esperado: 59 testes, nenhuma falha.

- [ ] **Passo 6: commit**

```bash
git add -A && git commit -m "Remind once and hand unanswered orders to the shop"
```

---

### Tarefa 5: Provar que ninguém apaga a resposta de ninguém

As travas já existem, então estes testes passam na primeira vez. Um teste que nunca falhou não prova nada, por isso o Passo 3 retira cada trava e confere que ele acusa.

**Arquivos:**
- Criar: `Race.java`, `message/ConcurrentJobsTest.java` (testes)
- Mudar: `order/OrderConcurrencyTest.java`, que passa a usar `Race`

- [ ] **Passo 1: separar a disputa e escrever os testes**

`src/test/java/dev/naporta/Race.java`:

````java
package dev.naporta;

import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import dev.naporta.order.TransitionDeniedException;

public record Race<A, B>(Attempt<A> first, Attempt<B> second) {

	public record Attempt<T>(T value, TransitionDeniedException denied) {

		public boolean succeeded() {
			return denied == null;
		}

	}

	public static <A, B> Race<A, B> between(Callable<A> first, Callable<B> second) throws Exception {
		var start = new CyclicBarrier(2);
		try (var pool = Executors.newFixedThreadPool(2)) {
			var one = pool.submit(() -> attempt(start, first));
			var two = pool.submit(() -> attempt(start, second));
			return new Race<>(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS));
		}
	}

	public static Race<Object, Object> between(Runnable first, Runnable second) throws Exception {
		return between(Executors.callable(first), Executors.callable(second));
	}

	private static <T> Attempt<T> attempt(CyclicBarrier start, Callable<T> action) throws Exception {
		start.await(10, TimeUnit.SECONDS);
		try {
			return new Attempt<>(action.call(), null);
		}
		catch (TransitionDeniedException denied) {
			return new Attempt<>(null, denied);
		}
	}

}
````

Em `src/test/java/dev/naporta/order/OrderConcurrencyTest.java`:

````diff
--- a/src/test/java/dev/naporta/order/OrderConcurrencyTest.java
+++ b/src/test/java/dev/naporta/order/OrderConcurrencyTest.java
@@ -4,15 +4,12 @@ import static org.assertj.core.api.Assertions.assertThat;
 
 import java.util.ArrayList;
 import java.util.List;
-import java.util.concurrent.Callable;
-import java.util.concurrent.CyclicBarrier;
-import java.util.concurrent.Executors;
-import java.util.concurrent.TimeUnit;
 
 import org.junit.jupiter.api.RepeatedTest;
 import org.springframework.beans.factory.annotation.Autowired;
 
 import dev.naporta.IntegrationTest;
+import dev.naporta.Race;
 
 class OrderConcurrencyTest extends IntegrationTest {
 
@@ -26,7 +23,7 @@ class OrderConcurrencyTest extends IntegrationTest {
 	void createsOneOrderWhenSentTwice() throws Exception {
 		var request = Orders.order(Orders.number());
 
-		var race = race(() -> service.create(request), () -> service.create(request));
+		var race = Race.between(() -> service.create(request), () -> service.create(request));
 
 		assertThat(List.of(race.first().value().created(), race.second().value().created()))
 			.containsExactlyInAnyOrder(true, false);
@@ -38,7 +35,7 @@ class OrderConcurrencyTest extends IntegrationTest {
 		var number = confirmedOrder();
 		var token = tokenOf(number);
 
-		var race = race(() -> {
+		var race = Race.between(() -> {
 			service.cancelByCustomer(token);
 			return null;
 		}, () -> service.release(number));
@@ -58,7 +55,7 @@ class OrderConcurrencyTest extends IntegrationTest {
 		var number = confirmedOrder();
 		var token = tokenOf(number);
 
-		var race = race(() -> {
+		var race = Race.between(() -> {
 			service.correctAddress(token, Orders.correction());
 			return null;
 		}, () -> service.release(number));
@@ -73,7 +70,7 @@ class OrderConcurrencyTest extends IntegrationTest {
 	void neverShowsAStatusThatContradictsTheHistory() throws Exception {
 		var number = confirmedOrder();
 
-		var race = race(() -> {
+		var race = Race.between(() -> {
 			service.release(number);
 			return service.recordResult(number, OrderStatus.ENTREGUE, null);
 		}, () -> {
@@ -101,35 +98,4 @@ class OrderConcurrencyTest extends IntegrationTest {
 		return orders.findByNumber(number).orElseThrow().token();
 	}
 
-	private static <A, B> Race<A, B> race(Callable<A> first, Callable<B> second) throws Exception {
-		var start = new CyclicBarrier(2);
-		try (var pool = Executors.newFixedThreadPool(2)) {
-			var one = pool.submit(() -> attempt(start, first));
-			var two = pool.submit(() -> attempt(start, second));
-			return new Race<>(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS));
-		}
-	}
-
-	private static <T> Attempt<T> attempt(CyclicBarrier start, Callable<T> action) throws Exception {
-		start.await(10, TimeUnit.SECONDS);
-		try {
-			return new Attempt<>(action.call(), null);
-		}
-		catch (TransitionDeniedException denied) {
-			return new Attempt<>(null, denied);
-		}
-	}
-
-	private record Attempt<T>(T value, TransitionDeniedException denied) {
-
-		boolean succeeded() {
-			return denied == null;
-		}
-
-	}
-
-	private record Race<A, B>(Attempt<A> first, Attempt<B> second) {
-
-	}
-
 }
````

`src/test/java/dev/naporta/message/ConcurrentJobsTest.java`:

````java
package dev.naporta.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.naporta.IntegrationTest;
import dev.naporta.Race;
import dev.naporta.TestClock;
import dev.naporta.deadline.DeadlineJob;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.OrderView;
import dev.naporta.order.Orders;

class ConcurrentJobsTest extends IntegrationTest {

	@Autowired
	private DeadlineJob deadlines;

	@Autowired
	private MessageSender sender;

	@Autowired
	private MessageOutbox outbox;

	@Autowired
	private RecordingChannel channel;

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	@BeforeEach
	void clear() {
		messages = new Messages(jdbc);
		messages.clear();
		channel.reset();
	}

	@RepeatedTest(100)
	void writesOneMessageWhenTheOrderIsSentTwice() throws Exception {
		var request = Orders.order(Orders.number());

		Race.between(() -> orders.create(request), () -> orders.create(request));

		assertThat(messages.of(request.number())).hasSize(1);
	}

	@RepeatedTest(100)
	void sendsOnceWithTwoSenders() throws Exception {
		orders.create(Orders.order(Orders.number()));

		Race.between(sender::sendDue, sender::sendDue);

		assertThat(channel.sent()).hasSize(1);
	}

	@RepeatedTest(100)
	void remindsOnceWithTwoJobs() throws Exception {
		var number = sentOrder();
		clock.advance(Duration.ofHours(4));

		Race.between(deadlines::apply, deadlines::apply);

		assertThat(messages.of(number)).hasSize(2);
	}

	@RepeatedTest(100)
	void neverLosesAnAnswerThatArrivesAtTheDeadline() throws Exception {
		var number = sentOrder();
		var token = messages.of(number).getFirst().token();
		clock.advance(Duration.ofHours(24));

		var race = Race.between(() -> orders.confirmByCustomer(token), deadlines::apply);

		var order = orders.view(number);
		assertThat(race.first().succeeded()).isTrue();
		assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(order.history()).extracting(OrderView.Change::to)
			.isIn(List.of(OrderStatus.AGUARDANDO, OrderStatus.CONFIRMADO),
					List.of(OrderStatus.AGUARDANDO, OrderStatus.SEM_RESPOSTA, OrderStatus.CONFIRMADO));
	}

	@RepeatedTest(100)
	void neverLosesAnAnswerWhenSendingGivesUp() throws Exception {
		var number = Orders.number();
		orders.create(Orders.order(number));
		var token = messages.of(number).getFirst().token();
		for (var attempt = 1; attempt <= 5; attempt++) {
			outbox.claimNext();
			clock.advance(MessageOutbox.LEASE);
		}

		var race = Race.between(() -> orders.confirmByCustomer(token), sender::sendDue);

		assertThat(race.first().succeeded()).isTrue();
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
	}

	private String sentOrder() {
		var number = Orders.number();
		orders.create(Orders.order(number));
		sender.sendDue();
		return number;
	}

}
````

- [ ] **Passo 2: rodar**

Rodar: `caffeinate -i ./mvnw -q test -Dtest='ConcurrentJobsTest,OrderConcurrencyTest'`

Esperado: 900 testes, nenhuma falha.

- [ ] **Passo 3: retirar cada trava e ver falhar**

Fazer uma mudança por vez, rodar `./mvnw -q test -Dtest=ConcurrentJobsTest` e desfazer com `git checkout -- src/main` antes da próxima.

| Mudança temporária | Teste que precisa falhar | No protótipo |
|---|---|---|
| Apagar `for update skip locked` de `lockNextDue` | `sendsOnceWithTwoSenders` | 100 de 100 |
| Usar `findById` em `lockWaiting` | `remindsOnceWithTwoJobs` e `neverLosesAnAnswerWhenSendingGivesUp` | 100 e 99 de 100 |
| Usar `findById` em `expire` | `neverLosesAnAnswerThatArrivesAtTheDeadline` | 98 de 100 |

A quantidade exata varia com o computador. O que importa é haver falhas.

`writesOneMessageWhenTheOrderIsSentTwice` não está na tabela, porque quem o protege é o número único do banco, criado na etapa 1.

- [ ] **Passo 4: conferir que nada temporário ficou e fazer o commit**

```bash
git status --short src/main
git add -A && git commit -m "Prove that jobs and customers cannot overwrite each other"
```

Esperado: `git status` sem nenhuma linha.

---

### Tarefa 6: Rodar sozinho

**Arquivos:**
- Criar: `Scheduling.java`
- Mudar: `application.properties`
- Teste: `SchedulingTest.java`, `IntegrationTest.java`

- [ ] **Passo 1: escrever o teste**

O agendamento fica desligado nos outros testes, que chamam cada tarefa na hora certa. Só este o liga.

Em `src/test/java/dev/naporta/IntegrationTest.java`:

````diff
--- a/src/test/java/dev/naporta/IntegrationTest.java
+++ b/src/test/java/dev/naporta/IntegrationTest.java
@@ -6,7 +6,7 @@ import org.springframework.context.annotation.Import;
 
 import dev.naporta.message.RecordingChannel;
 
-@SpringBootTest(properties = "naporta.api-key=" + IntegrationTest.API_KEY)
+@SpringBootTest(properties = { "naporta.api-key=" + IntegrationTest.API_KEY, "naporta.scheduling.enabled=false" })
 @AutoConfigureMockMvc
 @Import({ TestcontainersConfiguration.class, TestClock.class, RecordingChannel.class })
 public abstract class IntegrationTest {
````

`src/test/java/dev/naporta/SchedulingTest.java`:

````java
package dev.naporta;

import static org.awaitility.Awaitility.await;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

import dev.naporta.message.Messages;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;

@TestPropertySource(properties = { "naporta.scheduling.enabled=true", "naporta.scheduling.messages-every=50ms",
		"naporta.scheduling.deadlines-every=50ms" })
class SchedulingTest extends IntegrationTest {

	@Autowired
	private OrderService orders;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void sendsRemindsAndExpiresByItself() {
		var messages = new Messages(jdbc);
		var number = Orders.number();
		orders.create(Orders.order(number));
		await().atMost(Duration.ofSeconds(10))
			.until(() -> messages.of(number).getFirst().status().equals("ENVIADA"));

		clock.advance(Duration.ofHours(4));
		await().atMost(Duration.ofSeconds(10))
			.until(() -> messages.of(number).size() == 2 && messages.of(number).getLast().status().equals("ENVIADA"));

		clock.advance(Duration.ofHours(20));
		await().atMost(Duration.ofSeconds(10))
			.until(() -> orders.view(number).status() == OrderStatus.SEM_RESPOSTA);
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=SchedulingTest`

Esperado: 1 erro depois de 10 segundos, `ConditionTimeout`, porque ninguém enviou a mensagem.

- [ ] **Passo 3: implementar**

`src/main/java/dev/naporta/Scheduling.java`:

````java
package dev.naporta;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import dev.naporta.deadline.DeadlineJob;
import dev.naporta.message.MessageSender;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("naporta.scheduling.enabled")
class Scheduling {

	private final MessageSender sender;

	private final DeadlineJob deadlines;

	Scheduling(MessageSender sender, DeadlineJob deadlines) {
		this.sender = sender;
		this.deadlines = deadlines;
	}

	@Scheduled(fixedDelayString = "${naporta.scheduling.messages-every}")
	void sendMessages() {
		sender.sendDue();
	}

	@Scheduled(fixedDelayString = "${naporta.scheduling.deadlines-every}")
	void applyDeadlines() {
		deadlines.apply();
	}

}
````

Em `src/main/resources/application.properties`:

````diff
--- a/src/main/resources/application.properties
+++ b/src/main/resources/application.properties
@@ -16,3 +16,6 @@ naporta.messages.max-attempts=5
 naporta.messages.retry-delay=1m
 naporta.deadlines.reminder-after=4h
 naporta.deadlines.expire-after=24h
+naporta.scheduling.enabled=true
+naporta.scheduling.messages-every=5s
+naporta.scheduling.deadlines-every=1m
````

- [ ] **Passo 4: rodar a suíte completa**

Rodar: `caffeinate -i ./mvnw -B verify`

Esperado: 960 testes, nenhuma falha.

- [ ] **Passo 5: commit**

```bash
git add -A && git commit -m "Run the message and deadline jobs on a schedule"
```

---

### Tarefa 7: Conferir fora dos testes

Os testes usam relógio e canal próprios. Esta tarefa confere o agendamento, o relógio e os registros verdadeiros.

- [ ] **Passo 1: subir com prazos de segundos**

```bash
cd ~/dev/naporta && source .local/env.sh
NAPORTA_DEADLINES_REMINDERAFTER=10s NAPORTA_DEADLINES_EXPIREAFTER=25s \
NAPORTA_SCHEDULING_MESSAGESEVERY=1s NAPORTA_SCHEDULING_DEADLINESEVERY=1s \
./mvnw spring-boot:run 2>&1 | tee .local/stage2.log
```

Esperado: `Started NaportaApplication`.

- [ ] **Passo 2: criar dois pedidos e responder só um, em outro terminal**

```bash
cd ~/dev/naporta && source .local/env.sh && KEY=$(cut -d= -f2 .env) && URL=http://localhost:8080/api/orders
api() { curl -sS -w '\n%{http_code}\n' -H "X-Api-Key: $KEY" -H 'Content-Type: application/json' "$@"; }
order() { api $URL -d '{"number":"'$1'","customerName":"Zuleica","customerPhone":"00955554444","items":[{"description":"Luminária","quantity":1}],"totalCents":15990,"freightOutCents":2350,"freightReturnCents":2350,"address":{"street":"Rua Inventada","streetNumber":"777","district":"Centro","postalCode":"00000-000","city":"Cidade Exemplo","state":"SC"}}'; }
order M-1; order M-2
api $URL/M-1/decision -d '{"decision":"confirmar","reason":"Confirmou por telefone"}'
sleep 30
api $URL/M-1; api $URL/M-2
docker compose exec -T postgres psql -U naporta -d naporta -Atc "select o.number, m.type, m.status, m.attempts from messages m join orders o on o.id = m.order_id where o.number like 'M-%' order by m.id"
```

Esperado:
- 201, 201, 200, 200 e 200.
- `M-1` em `confirmado`. `M-2` em `sem_resposta`, com autor `relogio` e detalhe `Prazo de resposta vencido`.
- `M-2` com `CONFIRMACAO` e `LEMBRETE`, as duas `ENVIADA`. `M-1` só com `CONFIRMACAO`: `ENVIADA`, ou `DESCARTADA` se a decisão chegou antes do envio.

- [ ] **Passo 3: procurar dados pessoais nos registros**

```bash
grep -c 'simulated message for order M-' .local/stage2.log
grep -cE "Zuleica|00955554444|Rua Inventada|/c/|$KEY" .local/stage2.log
```

Esperado: 2 ou 3 na primeira contagem e 0 na segunda. Depois, parar a aplicação com Ctrl+C.

- [ ] **Passo 4: revisão**

Rodar `/code-review` no diff da branch, corrigir os achados confirmados com um teste para cada um e repetir `caffeinate -i ./mvnw -B verify`.

- [ ] **Passo 5: mostrar ao Gustavo e pedir o OK para juntar com `main`**

```bash
git checkout main && git merge --no-ff feat/messages-and-deadlines -m "Merge messages and deadlines"
git branch -d feat/messages-and-deadlines && colima stop
```

---

## O que fica para as próximas etapas

| Item do desenho | Etapa |
|---|---|
| Página do cliente no link `/c/{código}`, painel com senha, números do painel | 3 |
| Perfil `demo` com celular simulado, README em inglês, publicação | 4 |
| Aviso no README de que uma mensagem pode sair repetida | 4 |
