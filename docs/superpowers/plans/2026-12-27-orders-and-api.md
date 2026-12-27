# Na Porta, etapa 1: regras e rotas. Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Objetivo:** a loja cadastra um pedido, registra a decisão, pede a liberação e informa o resultado, e nenhum pedido sem confirmação é liberado, nem com pedidos simultâneos.

**Arquitetura:** as mudanças permitidas ficam em uma tabela Java pura. Um único serviço aplica cada mudança com a linha do pedido travada no banco e grava o histórico na mesma transação. As rotas só traduzem HTTP para esse serviço.

**Tecnologia:** Java 25, Spring Boot 4.2.1, Maven, PostgreSQL 18, Flyway, Spring Data JPA, JUnit e Testcontainers.

**Documento de origem:** `docs/superpowers/specs/2026-12-27-naporta-v1-design.md`

---

## Antes de começar

- Trabalhar em `~/dev/naporta`, na branch `feat/orders-and-api`, criada a partir de `main`.
- O repositório ainda não está no GitHub. Não há PR nesta etapa, e o CI só roda depois da publicação. A junção com `main` é local e só com o OK do Gustavo.
- O e-mail do git nesta pasta já é o privado do GitHub. Não mudar.
- **O código deste plano ainda não foi compilado**, porque o computador não tem Java. Os módulos foram conferidos no Spring Initializr, e as principais classes e opções do Spring, do Jackson e do Testcontainers foram encontradas nos arquivos da versão 4.2.1. A lógica só será provada pelos testes. Se algo não compilar, corrigir o código e anotar a diferença no commit.
- Rodar a suíte com `caffeinate -i`, para o Mac não dormir no meio dos testes.

### Instalação (só com o OK do Gustavo)

```bash
brew install openjdk@25 colima docker docker-compose
mkdir -p ~/.docker/cli-plugins
ln -sfn "$(brew --prefix)/opt/docker-compose/bin/docker-compose" ~/.docker/cli-plugins/docker-compose
colima start --cpu 2 --memory 4
mkdir -p ~/dev/naporta/.local
cat > ~/dev/naporta/.local/env.sh <<'EOF'
export JAVA_HOME="$(brew --prefix openjdk@25)/libexec/openjdk.jdk/Contents/Home"
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
EOF
source ~/dev/naporta/.local/env.sh && "$JAVA_HOME/bin/java" -version && docker run --rm hello-world
```

Esperado: `openjdk version "25...` e `Hello from Docker!`.

Se os testes não alcançarem o banco, seguir a seção Colima da [documentação do Testcontainers](https://java.testcontainers.org/supported_docker_environment/), que acrescenta `colima start --network-address` e `TESTCONTAINERS_HOST_OVERRIDE`.

Todo comando `./mvnw` deste plano supõe `source .local/env.sh` no mesmo terminal.

## Convenções

- Rotas, campos do JSON e código em inglês. Os valores de situação, motivo e decisão ficam em português, como no desenho: `aguardando`, `recusa`, `confirmar`.
- A classe do pedido se chama `StoreOrder`, porque `Order` é palavra reservada nas consultas JPA.
- Repetir uma mudança que já aconteceu devolve o estado atual, sem nova linha no histórico. O desenho exige isso para liberação e resultado; aqui vale também para confirmar e cancelar, por causa do clique duplo.

## Arquivos

Código em `src/main/java/dev/naporta/`, testes em `src/test/java/dev/naporta/`.

| Arquivo | Responsabilidade |
|---|---|
| `NaportaApplication.java` | Início da aplicação e relógio |
| `order/OrderStatus`, `Actor`, `ReturnReason` | Valores fixos |
| `order/Transitions` | Mudanças permitidas, sem Spring nem banco |
| `order/Address`, `AddressCorrection`, `OrderItem`, `NewOrder` | Dados que entram |
| `order/StoreOrder`, `OrderEvent` e repositórios | Pedido e histórico no banco |
| `order/OrderService` | Único lugar que muda um pedido |
| `order/OrderView`, `CreateResult`, `ReleasedOrder` | Dados que saem |
| `order/*Exception` | Pedido inexistente, mudança negada e conteúdo diferente |
| `api/OrderController`, `DecisionRequest`, `ResultRequest`, `ApiErrors` | Rotas e erros |
| `api/ApiKeyFilter`, `ApiConfig`, `NaportaProperties` | Chave de acesso da loja |
| `src/main/resources/db/migration/V1__orders.sql` | Tabelas |

A fila de mensagens é da etapa 2. A página do cliente é da etapa 3, mas as ações do cliente já existem no serviço, porque os testes de concorrência precisam delas.

---

### Tarefa 1: Projeto base

**Arquivos:**
- Criar: `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `.gitignore`, `.gitattributes`, `compose.yaml`, `.github/workflows/ci.yml`
- Criar: `src/main/java/dev/naporta/NaportaApplication.java`, `src/main/resources/application.properties`
- Teste: `src/test/java/dev/naporta/TestcontainersConfiguration.java`, `IntegrationTest.java`, `NaportaApplicationTests.java`

- [ ] **Passo 1: criar a branch e trazer o Maven Wrapper**

O wrapper baixa a versão certa do Maven sozinho, então ninguém precisa instalar o Maven.

```bash
cd ~/dev/naporta && git checkout -b feat/orders-and-api
T=$(mktemp -d) && curl -sS 'https://start.spring.io/starter.tgz?type=maven-project&language=java&bootVersion=4.2.1&javaVersion=25&groupId=dev.naporta&artifactId=naporta' | tar xz -C "$T"
cp -R "$T/mvnw" "$T/mvnw.cmd" "$T/.mvn" "$T/.gitattributes" .
```

- [ ] **Passo 2: criar os arquivos de configuração**

`pom.xml`:

````xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
	xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
	<modelVersion>4.0.0</modelVersion>
	<parent>
		<groupId>org.springframework.boot</groupId>
		<artifactId>spring-boot-starter-parent</artifactId>
		<version>4.2.1</version>
		<relativePath/>
	</parent>
	<groupId>dev.naporta</groupId>
	<artifactId>naporta</artifactId>
	<version>0.1.0</version>
	<name>naporta</name>
	<properties>
		<java.version>25</java.version>
	</properties>
	<dependencies>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-webmvc</artifactId>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-validation</artifactId>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-data-jpa</artifactId>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-flyway</artifactId>
		</dependency>
		<dependency>
			<groupId>org.flywaydb</groupId>
			<artifactId>flyway-database-postgresql</artifactId>
		</dependency>
		<dependency>
			<groupId>org.postgresql</groupId>
			<artifactId>postgresql</artifactId>
			<scope>runtime</scope>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-docker-compose</artifactId>
			<scope>runtime</scope>
			<optional>true</optional>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-webmvc-test</artifactId>
			<scope>test</scope>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-data-jpa-test</artifactId>
			<scope>test</scope>
		</dependency>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-testcontainers</artifactId>
			<scope>test</scope>
		</dependency>
		<dependency>
			<groupId>org.testcontainers</groupId>
			<artifactId>testcontainers-postgresql</artifactId>
			<scope>test</scope>
		</dependency>
	</dependencies>
	<build>
		<plugins>
			<plugin>
				<groupId>org.springframework.boot</groupId>
				<artifactId>spring-boot-maven-plugin</artifactId>
			</plugin>
		</plugins>
	</build>
</project>
````

`.gitignore`:

````
target/
.env
.local/
.idea/
*.iml
.vscode/
.DS_Store
````

`compose.yaml`:

````yaml
services:
  postgres:
    image: 'postgres:18'
    environment:
      - 'POSTGRES_DB=naporta'
      - 'POSTGRES_USER=naporta'
      - 'POSTGRES_PASSWORD=naporta'
    ports:
      - '127.0.0.1::5432'
````

`src/main/resources/application.properties`:

````properties
spring.application.name=naporta
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
spring.mvc.problemdetails.enabled=true
spring.jackson.datatype.enum.write-enums-to-lowercase=true
spring.jackson.mapper.accept-case-insensitive-enums=true
````

`.github/workflows/ci.yml`:

````yaml
name: CI

on:
  pull_request:
  push:
    branches: [main]

permissions:
  contents: read

concurrency:
  group: ci-${{ github.ref }}
  cancel-in-progress: ${{ github.event_name == 'pull_request' }}

jobs:
  test:
    runs-on: ubuntu-latest
    timeout-minutes: 15
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: 25
          cache: maven
      - run: ./mvnw -B verify
````

- [ ] **Passo 3: escrever o teste que sobe tudo**

`src/test/java/dev/naporta/TestcontainersConfiguration.java`:

````java
package dev.naporta;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return new PostgreSQLContainer("postgres:18");
	}

}
````

`src/test/java/dev/naporta/IntegrationTest.java`:

````java
package dev.naporta;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

}
````

`src/test/java/dev/naporta/NaportaApplicationTests.java`:

````java
package dev.naporta;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class NaportaApplicationTests extends IntegrationTest {

	@Autowired
	private Clock clock;

	@Test
	void startsWithADatabaseAndAClock() {
		assertThat(clock.instant()).isBeforeOrEqualTo(Instant.now());
	}

}
````

- [ ] **Passo 4: rodar e ver falhar**

Rodar: `caffeinate -i ./mvnw -q test`

Esperado: falha, porque não existe uma classe `@SpringBootApplication`.

- [ ] **Passo 5: criar a aplicação**

O relógio anda em milissegundos porque o PostgreSQL guarda menos casas decimais que o Java. Sem isso, um pedido lido do banco seria diferente do recém-criado.

`src/main/java/dev/naporta/NaportaApplication.java`:

````java
package dev.naporta;

import java.time.Clock;
import java.time.ZoneOffset;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class NaportaApplication {

	public static void main(String[] args) {
		SpringApplication.run(NaportaApplication.class, args);
	}

	@Bean
	Clock clock() {
		return Clock.tickMillis(ZoneOffset.UTC);
	}

}
````

- [ ] **Passo 6: rodar e ver passar**

Rodar: `caffeinate -i ./mvnw test`

Esperado: `Tests run: 1, Failures: 0` e `BUILD SUCCESS`.

- [ ] **Passo 7: commit**

```bash
git add -A && git status --short
git commit -m "Set up the Spring Boot project with a real database in tests"
```

Conferir no `git status` que `.local/` não aparece.

---

### Tarefa 2: Mudanças permitidas

**Arquivos:**
- Criar: `order/OrderStatus.java`, `order/Actor.java`, `order/ReturnReason.java`, `order/Transitions.java`
- Teste: `order/TransitionsTest.java`

- [ ] **Passo 1: escrever o teste**

O teste percorre as 147 combinações (7 situações × 7 situações × 3 autores) e compara com a lista do desenho, escrita à mão.

`src/test/java/dev/naporta/order/TransitionsTest.java`:

````java
package dev.naporta.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

class TransitionsTest {

	private static final Set<String> EXPECTED = Set.of(
			"AGUARDANDO > CONFIRMADO por CLIENTE",
			"AGUARDANDO > CONFIRMADO por LOJA",
			"AGUARDANDO > CANCELADO por CLIENTE",
			"AGUARDANDO > CANCELADO por LOJA",
			"AGUARDANDO > SEM_RESPOSTA por RELOGIO",
			"SEM_RESPOSTA > CONFIRMADO por CLIENTE",
			"SEM_RESPOSTA > CONFIRMADO por LOJA",
			"SEM_RESPOSTA > CANCELADO por CLIENTE",
			"SEM_RESPOSTA > CANCELADO por LOJA",
			"CONFIRMADO > CANCELADO por CLIENTE",
			"CONFIRMADO > CANCELADO por LOJA",
			"CONFIRMADO > LIBERADO por LOJA",
			"LIBERADO > ENTREGUE por LOJA",
			"LIBERADO > DEVOLVIDO por LOJA");

	@Test
	void allowsExactlyTheChangesInTheDesign() {
		var allowed = new TreeSet<String>();
		for (var from : OrderStatus.values()) {
			for (var to : OrderStatus.values()) {
				for (var actor : Actor.values()) {
					if (Transitions.allowed(from, to, actor)) {
						allowed.add(from + " > " + to + " por " + actor);
					}
				}
			}
		}
		assertThat(allowed).containsExactlyInAnyOrderElementsOf(EXPECTED);
	}

	@Test
	void acceptsAddressCorrectionOnlyBeforeRelease() {
		var accepting = new TreeSet<OrderStatus>();
		for (var status : OrderStatus.values()) {
			if (Transitions.acceptsAddressCorrection(status)) {
				accepting.add(status);
			}
		}
		assertThat(accepting).containsExactlyInAnyOrder(OrderStatus.AGUARDANDO, OrderStatus.SEM_RESPOSTA,
				OrderStatus.CONFIRMADO);
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=TransitionsTest`

Esperado: erro de compilação, `cannot find symbol: variable OrderStatus`.

- [ ] **Passo 3: implementar**

`order/OrderStatus.java`:

````java
package dev.naporta.order;

public enum OrderStatus {

	AGUARDANDO, SEM_RESPOSTA, CONFIRMADO, LIBERADO, ENTREGUE, DEVOLVIDO, CANCELADO

}
````

`order/Actor.java`:

````java
package dev.naporta.order;

public enum Actor {

	CLIENTE, LOJA, RELOGIO

}
````

`order/ReturnReason.java`:

````java
package dev.naporta.order;

public enum ReturnReason {

	RECUSA, AUSENCIA, ENDERECO

}
````

`order/Transitions.java`:

````java
package dev.naporta.order;

import static dev.naporta.order.Actor.CLIENTE;
import static dev.naporta.order.Actor.LOJA;
import static dev.naporta.order.Actor.RELOGIO;
import static dev.naporta.order.OrderStatus.AGUARDANDO;
import static dev.naporta.order.OrderStatus.CANCELADO;
import static dev.naporta.order.OrderStatus.CONFIRMADO;
import static dev.naporta.order.OrderStatus.DEVOLVIDO;
import static dev.naporta.order.OrderStatus.ENTREGUE;
import static dev.naporta.order.OrderStatus.LIBERADO;
import static dev.naporta.order.OrderStatus.SEM_RESPOSTA;

import java.util.Map;
import java.util.Set;

final class Transitions {

	private static final Map<OrderStatus, Map<OrderStatus, Set<Actor>>> ALLOWED = Map.of(
			AGUARDANDO, Map.of(
					CONFIRMADO, Set.of(CLIENTE, LOJA),
					CANCELADO, Set.of(CLIENTE, LOJA),
					SEM_RESPOSTA, Set.of(RELOGIO)),
			SEM_RESPOSTA, Map.of(
					CONFIRMADO, Set.of(CLIENTE, LOJA),
					CANCELADO, Set.of(CLIENTE, LOJA)),
			CONFIRMADO, Map.of(
					CANCELADO, Set.of(CLIENTE, LOJA),
					LIBERADO, Set.of(LOJA)),
			LIBERADO, Map.of(
					ENTREGUE, Set.of(LOJA),
					DEVOLVIDO, Set.of(LOJA)));

	private static final Set<OrderStatus> ADDRESS_OPEN = Set.of(AGUARDANDO, SEM_RESPOSTA, CONFIRMADO);

	private Transitions() {
	}

	static boolean allowed(OrderStatus from, OrderStatus to, Actor actor) {
		return ALLOWED.getOrDefault(from, Map.of()).getOrDefault(to, Set.of()).contains(actor);
	}

	static boolean acceptsAddressCorrection(OrderStatus status) {
		return ADDRESS_OPEN.contains(status);
	}

}
````

- [ ] **Passo 4: rodar e ver passar**

Rodar: `./mvnw test -Dtest=TransitionsTest`

Esperado: `Tests run: 2, Failures: 0`.

- [ ] **Passo 5: commit**

```bash
git add src && git commit -m "Define which order changes are allowed and by whom"
```

---

### Tarefa 3: Cadastrar o pedido uma única vez

**Arquivos:**
- Criar: `src/main/resources/db/migration/V1__orders.sql`
- Criar em `order/`: `Address`, `AddressCorrection`, `OrderItem`, `NewOrder`, `StoreOrder`, `OrderEvent`, `OrderRepository`, `OrderEventRepository`, `OrderView`, `CreateResult`, `ContentConflictException`, `OrderNotFoundException`, `OrderService`
- Teste: `order/Orders.java` (dados de exemplo), `order/CreateOrderTest.java`

- [ ] **Passo 1: escrever os dados de exemplo e o teste**

`src/test/java/dev/naporta/order/Orders.java`:

````java
package dev.naporta.order;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class Orders {

	private static final AtomicInteger NEXT = new AtomicInteger();

	private Orders() {
	}

	public static String number() {
		return "T-" + NEXT.incrementAndGet();
	}

	public static NewOrder order(String number) {
		return order(number, 15990L);
	}

	public static NewOrder order(String number, long totalCents) {
		return new NewOrder(number, "Maria", "00900000000", List.of(new OrderItem("Luminária de mesa", 1)), totalCents,
				2350L, 2350L,
				new Address("Rua das Flores", "100", null, "Centro", "00000-000", "Cidade Exemplo", "SC"));
	}

	public static AddressCorrection correction() {
		return new AddressCorrection("Rua das Palmeiras", "200", "Casa 2", "Centro", "00000-001");
	}

}
````

`src/test/java/dev/naporta/order/CreateOrderTest.java`:

````java
package dev.naporta.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.naporta.IntegrationTest;

class CreateOrderTest extends IntegrationTest {

	@Autowired
	private OrderService service;

	@Autowired
	private OrderRepository orders;

	@Test
	void startsWaitingWithOneHistoryLine() {
		var result = service.create(Orders.order(Orders.number()));

		assertThat(result.created()).isTrue();
		assertThat(result.order().status()).isEqualTo(OrderStatus.AGUARDANDO);
		assertThat(result.order().items()).containsExactly(new OrderItem("Luminária de mesa", 1));
		assertThat(result.order().history()).singleElement().satisfies(change -> {
			assertThat(change.from()).isNull();
			assertThat(change.to()).isEqualTo(OrderStatus.AGUARDANDO);
			assertThat(change.actor()).isEqualTo(Actor.LOJA);
		});
	}

	@Test
	void returnsTheSameOrderWhenRepeated() {
		var request = Orders.order(Orders.number());
		var first = service.create(request);
		var second = service.create(request);

		assertThat(second.created()).isFalse();
		assertThat(second.order()).isEqualTo(first.order());
	}

	@Test
	void refusesTheSameNumberWithOtherContent() {
		var number = Orders.number();
		service.create(Orders.order(number, 15990L));

		assertThatThrownBy(() -> service.create(Orders.order(number, 9990L)))
			.isInstanceOf(ContentConflictException.class);
	}

	@Test
	void givesEachOrderALongRandomToken() {
		var one = Orders.number();
		var other = Orders.number();
		service.create(Orders.order(one));
		service.create(Orders.order(other));

		var token = orders.findByNumber(one).orElseThrow().token();
		assertThat(token).matches("[A-Za-z0-9_-]{43}");
		assertThat(token).isNotEqualTo(orders.findByNumber(other).orElseThrow().token());
	}

	@Test
	void failsToShowAnUnknownOrder() {
		assertThatThrownBy(() -> service.view("nao-existe")).isInstanceOf(OrderNotFoundException.class);
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=CreateOrderTest`

Esperado: erro de compilação, `cannot find symbol: class NewOrder`.

- [ ] **Passo 3: criar as tabelas**

As regras também ficam no banco. Assim, um erro no código não grava uma devolução sem motivo.

`src/main/resources/db/migration/V1__orders.sql`:

````sql
create table orders (
    id bigint generated by default as identity primary key,
    number text not null unique,
    content_hash text not null,
    token text not null unique,
    customer_name text not null,
    customer_phone text not null,
    total_cents bigint not null check (total_cents > 0),
    freight_out_cents bigint not null check (freight_out_cents >= 0),
    freight_return_cents bigint not null check (freight_return_cents >= 0),
    street text not null,
    street_number text not null,
    complement text,
    district text not null,
    postal_code text not null,
    city text not null,
    state text not null,
    status text not null check (status in
        ('AGUARDANDO', 'SEM_RESPOSTA', 'CONFIRMADO', 'LIBERADO', 'ENTREGUE', 'DEVOLVIDO', 'CANCELADO')),
    return_reason text check (return_reason in ('RECUSA', 'AUSENCIA', 'ENDERECO')),
    created_at timestamptz not null,
    status_since timestamptz not null,
    check ((status = 'DEVOLVIDO') = (return_reason is not null))
);

create table order_items (
    order_id bigint not null references orders (id),
    line integer not null,
    description text not null,
    quantity integer not null check (quantity > 0),
    primary key (order_id, line)
);

create table order_history (
    id bigint generated by default as identity primary key,
    order_id bigint not null references orders (id),
    from_status text,
    to_status text not null,
    actor text not null check (actor in ('CLIENTE', 'LOJA', 'RELOGIO')),
    detail text,
    happened_at timestamptz not null
);

create index order_history_order_id on order_history (order_id);
````

- [ ] **Passo 4: criar os dados que entram**

`order/Address.java`:

````java
package dev.naporta.order;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Embeddable
public record Address(
		@NotBlank @Size(max = 120) String street,
		@NotBlank @Size(max = 20) String streetNumber,
		@Size(max = 80) String complement,
		@NotBlank @Size(max = 80) String district,
		@NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}") String postalCode,
		@NotBlank @Size(max = 80) String city,
		@NotBlank @Pattern(regexp = "[A-Z]{2}") String state) {

	Address corrected(AddressCorrection correction) {
		return new Address(correction.street(), correction.streetNumber(), correction.complement(),
				correction.district(), correction.postalCode(), city, state);
	}

}
````

`order/AddressCorrection.java`:

````java
package dev.naporta.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressCorrection(
		@NotBlank @Size(max = 120) String street,
		@NotBlank @Size(max = 20) String streetNumber,
		@Size(max = 80) String complement,
		@NotBlank @Size(max = 80) String district,
		@NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}") String postalCode) {

}
````

`order/OrderItem.java`:

````java
package dev.naporta.order;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Embeddable
public record OrderItem(@NotBlank @Size(max = 200) String description, @Positive int quantity) {

}
````

`order/NewOrder.java`:

````java
package dev.naporta.order;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record NewOrder(
		@NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{0,63}") String number,
		@NotBlank @Size(max = 60) String customerName,
		@NotBlank @Pattern(regexp = "\\+?\\d{10,15}") String customerPhone,
		@NotEmpty @Size(max = 100) List<@NotNull @Valid OrderItem> items,
		@NotNull @Positive Long totalCents,
		@NotNull @PositiveOrZero Long freightOutCents,
		@NotNull @PositiveOrZero Long freightReturnCents,
		@NotNull @Valid Address address) {

}
````

- [ ] **Passo 5: criar o pedido, o histórico e os repositórios**

`order/StoreOrder.java`:

````java
package dev.naporta.order;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
class StoreOrder {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String number;

	private String contentHash;

	private String token;

	private String customerName;

	private String customerPhone;

	@ElementCollection
	@CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
	@OrderColumn(name = "line")
	private List<OrderItem> items = new ArrayList<>();

	private long totalCents;

	private long freightOutCents;

	private long freightReturnCents;

	@Embedded
	private Address address;

	@Enumerated(EnumType.STRING)
	private OrderStatus status;

	@Enumerated(EnumType.STRING)
	private ReturnReason returnReason;

	private Instant createdAt;

	private Instant statusSince;

	protected StoreOrder() {
	}

	StoreOrder(NewOrder request, String contentHash, String token, Instant now) {
		this.number = request.number();
		this.contentHash = contentHash;
		this.token = token;
		this.customerName = request.customerName();
		this.customerPhone = request.customerPhone();
		this.items.addAll(request.items());
		this.totalCents = request.totalCents();
		this.freightOutCents = request.freightOutCents();
		this.freightReturnCents = request.freightReturnCents();
		this.address = request.address();
		this.status = OrderStatus.AGUARDANDO;
		this.createdAt = now;
		this.statusSince = now;
	}

	void changeStatus(OrderStatus status, ReturnReason returnReason, Instant now) {
		this.status = status;
		this.returnReason = returnReason;
		this.statusSince = now;
	}

	void changeAddress(Address address) {
		this.address = address;
	}

	Long id() {
		return id;
	}

	String number() {
		return number;
	}

	String contentHash() {
		return contentHash;
	}

	String token() {
		return token;
	}

	String customerName() {
		return customerName;
	}

	String customerPhone() {
		return customerPhone;
	}

	List<OrderItem> items() {
		return List.copyOf(items);
	}

	long totalCents() {
		return totalCents;
	}

	long freightOutCents() {
		return freightOutCents;
	}

	long freightReturnCents() {
		return freightReturnCents;
	}

	Address address() {
		return address;
	}

	OrderStatus status() {
		return status;
	}

	ReturnReason returnReason() {
		return returnReason;
	}

	Instant createdAt() {
		return createdAt;
	}

	Instant statusSince() {
		return statusSince;
	}

}
````

`order/OrderEvent.java`:

````java
package dev.naporta.order;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_history")
class OrderEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	@Enumerated(EnumType.STRING)
	private OrderStatus fromStatus;

	@Enumerated(EnumType.STRING)
	private OrderStatus toStatus;

	@Enumerated(EnumType.STRING)
	private Actor actor;

	private String detail;

	private Instant happenedAt;

	protected OrderEvent() {
	}

	OrderEvent(Long orderId, OrderStatus fromStatus, OrderStatus toStatus, Actor actor, String detail,
			Instant happenedAt) {
		this.orderId = orderId;
		this.fromStatus = fromStatus;
		this.toStatus = toStatus;
		this.actor = actor;
		this.detail = detail;
		this.happenedAt = happenedAt;
	}

	OrderView.Change toChange() {
		return new OrderView.Change(fromStatus, toStatus, actor, detail, happenedAt);
	}

}
````

`order/OrderRepository.java`:

````java
package dev.naporta.order;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderRepository extends JpaRepository<StoreOrder, Long> {

	Optional<StoreOrder> findByNumber(String number);

}
````

`order/OrderEventRepository.java`:

````java
package dev.naporta.order;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderEventRepository extends JpaRepository<OrderEvent, Long> {

	List<OrderEvent> findByOrderIdOrderById(Long orderId);

}
````

- [ ] **Passo 6: criar os dados que saem e os erros**

O código do link não aparece em `OrderView`: ele é do cliente, e quem o tem pode confirmar a compra.

`order/OrderView.java`:

````java
package dev.naporta.order;

import java.time.Instant;
import java.util.List;

public record OrderView(String number, OrderStatus status, ReturnReason returnReason, String customerName,
		String customerPhone, List<OrderItem> items, long totalCents, long freightOutCents, long freightReturnCents,
		Address address, Instant createdAt, Instant statusSince, List<Change> history) {

	public record Change(OrderStatus from, OrderStatus to, Actor actor, String detail, Instant at) {

	}

}
````

`order/CreateResult.java`:

````java
package dev.naporta.order;

public record CreateResult(OrderView order, boolean created) {

}
````

`order/OrderNotFoundException.java`:

````java
package dev.naporta.order;

public class OrderNotFoundException extends RuntimeException {

	OrderNotFoundException() {
		super("order not found");
	}

}
````

`order/ContentConflictException.java`:

````java
package dev.naporta.order;

public class ContentConflictException extends RuntimeException {

	ContentConflictException(String number) {
		super("order " + number + " already exists with other content");
	}

}
````

- [ ] **Passo 7: criar o serviço**

Dois cadastros simultâneos passam ambos pela primeira busca. O número único do banco barra o segundo, e o PostgreSQL cancela a transação dele inteira. Por isso a nova busca acontece em outra transação, e `create` usa `TransactionTemplate` em vez de `@Transactional`.

`order/OrderService.java`:

````java
package dev.naporta.order;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.databind.json.JsonMapper;

@Service
public class OrderService {

	private final OrderRepository orders;

	private final OrderEventRepository events;

	private final TransactionTemplate transactions;

	private final JsonMapper json;

	private final Clock clock;

	private final SecureRandom random = new SecureRandom();

	OrderService(OrderRepository orders, OrderEventRepository events, TransactionTemplate transactions, JsonMapper json,
			Clock clock) {
		this.orders = orders;
		this.events = events;
		this.transactions = transactions;
		this.json = json;
		this.clock = clock;
	}

	public CreateResult create(NewOrder request) {
		var hash = hash(request);
		try {
			return transactions.execute(tx -> existing(request.number(), hash).orElseGet(() -> insert(request, hash)));
		}
		catch (DataIntegrityViolationException conflict) {
			return transactions.execute(tx -> existing(request.number(), hash).orElseThrow(() -> conflict));
		}
	}

	@Transactional(readOnly = true)
	public OrderView view(String number) {
		return toView(orders.findByNumber(number).orElseThrow(OrderNotFoundException::new));
	}

	private Optional<CreateResult> existing(String number, String hash) {
		return orders.findByNumber(number).map(order -> {
			if (!order.contentHash().equals(hash)) {
				throw new ContentConflictException(number);
			}
			return new CreateResult(toView(order), false);
		});
	}

	private CreateResult insert(NewOrder request, String hash) {
		var now = clock.instant();
		var order = orders.saveAndFlush(new StoreOrder(request, hash, randomToken(), now));
		events.save(new OrderEvent(order.id(), null, order.status(), Actor.LOJA, null, now));
		return new CreateResult(toView(order), true);
	}

	private OrderView toView(StoreOrder order) {
		var history = events.findByOrderIdOrderById(order.id()).stream().map(OrderEvent::toChange).toList();
		return new OrderView(order.number(), order.status(), order.returnReason(), order.customerName(),
				order.customerPhone(), order.items(), order.totalCents(), order.freightOutCents(),
				order.freightReturnCents(), order.address(), order.createdAt(), order.statusSince(), history);
	}

	private String randomToken() {
		var bytes = new byte[32];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private String hash(NewOrder request) {
		try {
			var digest = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(request));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException(impossible);
		}
	}

}
````

- [ ] **Passo 8: rodar e ver passar**

Rodar: `caffeinate -i ./mvnw test`

Esperado: `Tests run: 8, Failures: 0`. Se o início falhar com `Schema validation`, a mensagem diz qual coluna difere da classe; corrigir a migração.

- [ ] **Passo 9: commit**

```bash
git add src && git commit -m "Store each order once, even when the shop sends it twice"
```

---

### Tarefa 4: Mudar o pedido

**Arquivos:**
- Criar em `order/`: `ReleasedOrder`, `TransitionDeniedException`
- Modificar: `order/OrderRepository.java`, `order/OrderService.java`
- Teste: `order/ChangeOrderTest.java`

- [ ] **Passo 1: escrever o teste**

`src/test/java/dev/naporta/order/ChangeOrderTest.java`:

````java
package dev.naporta.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.naporta.IntegrationTest;

class ChangeOrderTest extends IntegrationTest {

	@Autowired
	private OrderService service;

	@Autowired
	private OrderRepository orders;

	private String number;

	private String token;

	@BeforeEach
	void createOrder() {
		number = Orders.number();
		service.create(Orders.order(number));
		token = orders.findByNumber(number).orElseThrow().token();
	}

	@Test
	void goesFromConfirmationToDelivery() {
		service.confirmByCustomer(token);
		var released = service.release(number);
		var delivered = service.recordResult(number, OrderStatus.ENTREGUE, null);

		assertThat(released.address().street()).isEqualTo("Rua das Flores");
		assertThat(delivered.status()).isEqualTo(OrderStatus.ENTREGUE);
		assertThat(delivered.history()).extracting(OrderView.Change::to)
			.containsExactly(OrderStatus.AGUARDANDO, OrderStatus.CONFIRMADO, OrderStatus.LIBERADO,
					OrderStatus.ENTREGUE);
		assertThat(delivered.history()).extracting(OrderView.Change::actor)
			.containsExactly(Actor.LOJA, Actor.CLIENTE, Actor.LOJA, Actor.LOJA);
	}

	@Test
	void neverReleasesWithoutConfirmation() {
		assertThatThrownBy(() -> service.release(number))
			.isInstanceOfSatisfying(TransitionDeniedException.class,
					denied -> assertThat(denied.current()).isEqualTo(OrderStatus.AGUARDANDO));
		assertThat(service.view(number).history()).hasSize(1);
	}

	@Test
	void refusesToCancelAfterRelease() {
		service.confirmByCustomer(token);
		service.release(number);

		assertThatThrownBy(() -> service.cancelByCustomer(token)).isInstanceOf(TransitionDeniedException.class);
		assertThat(service.view(number).status()).isEqualTo(OrderStatus.LIBERADO);
	}

	@Test
	void recordsWhyTheShopDecided() {
		var confirmed = service.confirmByShop(number, "Confirmou por telefone");

		assertThat(confirmed.history().getLast().actor()).isEqualTo(Actor.LOJA);
		assertThat(confirmed.history().getLast().detail()).isEqualTo("Confirmou por telefone");
		assertThat(service.cancelByShop(number, "Produto em falta").status()).isEqualTo(OrderStatus.CANCELADO);
	}

	@Test
	void recordsWhyTheParcelCameBack() {
		service.confirmByCustomer(token);
		service.release(number);
		var returned = service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);

		assertThat(returned.status()).isEqualTo(OrderStatus.DEVOLVIDO);
		assertThat(returned.returnReason()).isEqualTo(ReturnReason.RECUSA);
	}

	@Test
	void repeatsWithoutNewHistory() {
		service.confirmByCustomer(token);
		service.confirmByCustomer(token);
		var first = service.release(number);
		var second = service.release(number);
		service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.AUSENCIA);
		var repeated = service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.AUSENCIA);

		assertThat(second).isEqualTo(first);
		assertThat(repeated.history()).hasSize(4);
		assertThatThrownBy(() -> service.recordResult(number, OrderStatus.DEVOLVIDO, ReturnReason.RECUSA))
			.isInstanceOf(TransitionDeniedException.class);
	}

	@Test
	void putsTheCorrectedAddressOnTheLabel() {
		service.confirmByCustomer(token);
		service.correctAddress(token, Orders.correction());
		var address = service.release(number).address();

		assertThat(address.street()).isEqualTo("Rua das Palmeiras");
		assertThat(address.city()).isEqualTo("Cidade Exemplo");
		assertThatThrownBy(() -> service.correctAddress(token, Orders.correction()))
			.isInstanceOf(TransitionDeniedException.class);
	}

	@Test
	void acceptsTheOriginalOrderAgainAfterACorrection() {
		service.correctAddress(token, Orders.correction());
		var repeated = service.create(Orders.order(number));

		assertThat(repeated.created()).isFalse();
		assertThat(repeated.order().address().street()).isEqualTo("Rua das Palmeiras");
	}

	@Test
	void doesNotFindAWrongToken() {
		assertThatThrownBy(() -> service.confirmByCustomer("errado")).isInstanceOf(OrderNotFoundException.class);
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=ChangeOrderTest`

Esperado: erro de compilação, `cannot find symbol: method confirmByCustomer`.

- [ ] **Passo 3: criar os tipos e as buscas**

As buscas desta tarefa ainda não travam a linha. A trava entra na Tarefa 5, depois que um teste mostrar o problema.

`order/ReleasedOrder.java`:

````java
package dev.naporta.order;

public record ReleasedOrder(String number, OrderStatus status, Address address) {

}
````

`order/TransitionDeniedException.java`:

````java
package dev.naporta.order;

public class TransitionDeniedException extends RuntimeException {

	private final OrderStatus current;

	TransitionDeniedException(OrderStatus current) {
		super("order is " + current);
		this.current = current;
	}

	public OrderStatus current() {
		return current;
	}

}
````

`order/OrderRepository.java`, conteúdo completo:

````java
package dev.naporta.order;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderRepository extends JpaRepository<StoreOrder, Long> {

	Optional<StoreOrder> findByNumber(String number);

	Optional<StoreOrder> findForChangeByNumber(String number);

	Optional<StoreOrder> findForChangeByToken(String token);

}
````

- [ ] **Passo 4: acrescentar as mudanças ao serviço**

Em `order/OrderService.java`, inserir depois do método `view`:

````java
	@Transactional
	public void confirmByCustomer(String token) {
		change(byToken(token), OrderStatus.CONFIRMADO, null, Actor.CLIENTE, null);
	}

	@Transactional
	public void cancelByCustomer(String token) {
		change(byToken(token), OrderStatus.CANCELADO, null, Actor.CLIENTE, null);
	}

	@Transactional
	public void correctAddress(String token, AddressCorrection correction) {
		var order = byToken(token);
		if (!Transitions.acceptsAddressCorrection(order.status())) {
			throw new TransitionDeniedException(order.status());
		}
		var address = order.address().corrected(correction);
		if (address.equals(order.address())) {
			return;
		}
		order.changeAddress(address);
		events.save(new OrderEvent(order.id(), order.status(), order.status(), Actor.CLIENTE, "Endereço corrigido",
				clock.instant()));
	}

	@Transactional
	public OrderView confirmByShop(String number, String reason) {
		return toView(change(byNumber(number), OrderStatus.CONFIRMADO, null, Actor.LOJA, reason));
	}

	@Transactional
	public OrderView cancelByShop(String number, String reason) {
		return toView(change(byNumber(number), OrderStatus.CANCELADO, null, Actor.LOJA, reason));
	}

	@Transactional
	public ReleasedOrder release(String number) {
		var order = change(byNumber(number), OrderStatus.LIBERADO, null, Actor.LOJA, null);
		return new ReleasedOrder(order.number(), order.status(), order.address());
	}

	@Transactional
	public OrderView recordResult(String number, OrderStatus result, ReturnReason reason) {
		return toView(change(byNumber(number), result, reason, Actor.LOJA, null));
	}

	private StoreOrder byNumber(String number) {
		return orders.findForChangeByNumber(number).orElseThrow(OrderNotFoundException::new);
	}

	private StoreOrder byToken(String token) {
		return orders.findForChangeByToken(token).orElseThrow(OrderNotFoundException::new);
	}

	private StoreOrder change(StoreOrder order, OrderStatus to, ReturnReason reason, Actor actor, String detail) {
		if (order.status() == to && order.returnReason() == reason) {
			return order;
		}
		if (!Transitions.allowed(order.status(), to, actor)) {
			throw new TransitionDeniedException(order.status());
		}
		var now = clock.instant();
		events.save(new OrderEvent(order.id(), order.status(), to, actor, detail, now));
		order.changeStatus(to, reason, now);
		return order;
	}
````

- [ ] **Passo 5: rodar e ver passar**

Rodar: `caffeinate -i ./mvnw test`

Esperado: `Tests run: 17, Failures: 0`.

- [ ] **Passo 6: commit**

```bash
git add src && git commit -m "Release an order only after it is confirmed"
```

---

### Tarefa 5: Duas mudanças ao mesmo tempo

**Arquivos:**
- Modificar: `order/OrderRepository.java`
- Teste: `order/OrderConcurrencyTest.java`

- [ ] **Passo 1: escrever o teste**

Cada disputa começa com os dois lados parados na mesma barreira e é repetida 100 vezes.

`src/test/java/dev/naporta/order/OrderConcurrencyTest.java`:

````java
package dev.naporta.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;

import dev.naporta.IntegrationTest;

class OrderConcurrencyTest extends IntegrationTest {

	@Autowired
	private OrderService service;

	@Autowired
	private OrderRepository orders;

	@RepeatedTest(100)
	void createsOneOrderWhenSentTwice() throws Exception {
		var request = Orders.order(Orders.number());

		var race = race(() -> service.create(request), () -> service.create(request));

		assertThat(List.of(race.first().value().created(), race.second().value().created()))
			.containsExactlyInAnyOrder(true, false);
		assertThat(service.view(request.number()).history()).hasSize(1);
	}

	@RepeatedTest(100)
	void letsOnlyOneOfCancelAndReleaseWin() throws Exception {
		var number = confirmedOrder();
		var token = tokenOf(number);

		var race = race(() -> {
			service.cancelByCustomer(token);
			return null;
		}, () -> service.release(number));

		var winner = race.first().succeeded() ? OrderStatus.CANCELADO : OrderStatus.LIBERADO;
		var loser = race.first().succeeded() ? race.second() : race.first();
		var order = service.view(number);
		assertThat(race.first().succeeded()).isNotEqualTo(race.second().succeeded());
		assertThat(loser.denied().current()).isEqualTo(winner);
		assertThat(order.status()).isEqualTo(winner);
		assertThat(order.history()).extracting(OrderView.Change::to)
			.containsExactly(OrderStatus.AGUARDANDO, OrderStatus.CONFIRMADO, winner);
	}

	@RepeatedTest(100)
	void neverPrintsALabelWithAnAddressTheCustomerReplaced() throws Exception {
		var number = confirmedOrder();
		var token = tokenOf(number);

		var race = race(() -> {
			service.correctAddress(token, Orders.correction());
			return null;
		}, () -> service.release(number));

		var expected = race.first().succeeded() ? "Rua das Palmeiras" : "Rua das Flores";
		assertThat(race.second().succeeded()).isTrue();
		assertThat(race.second().value().address().street()).isEqualTo(expected);
		assertThat(service.view(number).address().street()).isEqualTo(expected);
	}

	private String confirmedOrder() {
		var number = Orders.number();
		service.create(Orders.order(number));
		service.confirmByCustomer(tokenOf(number));
		return number;
	}

	private String tokenOf(String number) {
		return orders.findByNumber(number).orElseThrow().token();
	}

	private static <A, B> Race<A, B> race(Callable<A> first, Callable<B> second) throws Exception {
		var start = new CyclicBarrier(2);
		try (var pool = Executors.newFixedThreadPool(2)) {
			var one = pool.submit(() -> attempt(start, first));
			var two = pool.submit(() -> attempt(start, second));
			return new Race<>(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS));
		}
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

	private record Attempt<T>(T value, TransitionDeniedException denied) {

		boolean succeeded() {
			return denied == null;
		}

	}

	private record Race<A, B>(Attempt<A> first, Attempt<B> second) {

	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `caffeinate -i ./mvnw test -Dtest=OrderConcurrencyTest`

Esperado: `createsOneOrderWhenSentTwice` passa nas 100 vezes, porque o número único do banco já resolve esse caso. As outras duas disputas falham em parte das repetições, com o cliente e a loja recebendo sucesso ao mesmo tempo. **Guardar o número de falhas para o commit.**

Se nenhuma repetição falhar, o teste não está provocando a disputa. Parar e corrigir o teste antes de seguir.

- [ ] **Passo 3: travar a linha do pedido**

A segunda transação espera a primeira terminar e só então lê o pedido, já com a situação nova.

`order/OrderRepository.java`, conteúdo completo:

````java
package dev.naporta.order;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

interface OrderRepository extends JpaRepository<StoreOrder, Long> {

	Optional<StoreOrder> findByNumber(String number);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<StoreOrder> findForChangeByNumber(String number);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<StoreOrder> findForChangeByToken(String token);

}
````

- [ ] **Passo 4: rodar e ver passar**

Rodar: `caffeinate -i ./mvnw test`

Esperado: `Tests run: 317, Failures: 0`.

- [ ] **Passo 5: commit**

No corpo do commit, trocar `N` e `M` pelas falhas vistas no Passo 2.

```bash
git add src && git commit -m "Lock the order while it changes" -m "Without the lock, N of 100 cancel/release races and M of 100 address/release races told both sides they had won."
```

---

### Tarefa 6: Rotas da loja

**Arquivos:**
- Criar em `api/`: `NaportaProperties`, `ApiKeyFilter`, `ApiConfig`, `DecisionRequest`, `ResultRequest`, `OrderController`, `ApiErrors`
- Criar: `.env.example`
- Modificar: `src/main/resources/application.properties`, `NaportaApplication.java`, `src/test/java/dev/naporta/IntegrationTest.java`
- Teste: `api/OrderControllerTest.java`, `api/NaportaPropertiesTest.java`

- [ ] **Passo 1: dar uma chave aos testes**

`src/test/java/dev/naporta/IntegrationTest.java`, conteúdo completo:

````java
package dev.naporta;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = "naporta.api-key=" + IntegrationTest.API_KEY)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

	protected static final String API_KEY = "test-key-test-key-test-key-test-key";

}
````

- [ ] **Passo 2: escrever os testes**

`src/test/java/dev/naporta/api/NaportaPropertiesTest.java`:

````java
package dev.naporta.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class NaportaPropertiesTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

	@ParameterizedTest
	@ValueSource(strings = { "", "curta" })
	void doesNotStartWithoutAStrongKey(String key) {
		runner.withPropertyValues("naporta.api-key=" + key).run(context -> assertThat(context).hasFailed());
	}

	@Test
	void startsWithAStrongKey() {
		runner.withPropertyValues("naporta.api-key=" + "a".repeat(32))
			.run(context -> assertThat(context).hasNotFailed());
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(NaportaProperties.class)
	static class Config {

	}

}
````

`src/test/java/dev/naporta/api/OrderControllerTest.java`:

````java
package dev.naporta.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.naporta.IntegrationTest;
import dev.naporta.order.Orders;

class OrderControllerTest extends IntegrationTest {

	private static final String ORDER = """
			{
			  "number": "%s",
			  "customerName": "Maria",
			  "customerPhone": "00900000000",
			  "items": [{"description": "Luminária de mesa", "quantity": 1}],
			  "totalCents": %d,
			  "freightOutCents": 2350,
			  "freightReturnCents": 2350,
			  "address": {
			    "street": "Rua das Flores", "streetNumber": "100", "district": "Centro",
			    "postalCode": "00000-000", "city": "Cidade Exemplo", "state": "SC"
			  }
			}
			""";

	@Autowired
	private MockMvcTester mvc;

	@Test
	void refusesRequestsWithoutTheRightKey() {
		assertThat(mvc.get().uri("/api/orders/x")).hasStatus(401);
		assertThat(mvc.get().uri("/api/orders/x").header("X-Api-Key", "errada")).hasStatus(401);
	}

	@Test
	void answers201ThenTheSameOrderWith200() {
		var number = Orders.number();
		var first = post("", ORDER.formatted(number, 15990));

		assertThat(first).hasStatus(201);
		assertThat(first).bodyJson().extractingPath("$.status").isEqualTo("aguardando");
		assertThat(first).bodyJson().doesNotHavePath("$.token");
		assertThat(post("", ORDER.formatted(number, 15990))).hasStatus(200);
		assertThat(post("", ORDER.formatted(number, 9990))).hasStatus(409);
	}

	@Test
	void refusesAnInvalidOrder() {
		assertThat(post("", ORDER.formatted("com espaço", 15990))).hasStatus(400);
		assertThat(post("", ORDER.formatted(Orders.number(), 0))).hasStatus(400);
		assertThat(post("", "{}")).hasStatus(400);
	}

	@Test
	void answers404ForAnUnknownOrder() {
		assertThat(get("/nao-existe")).hasStatus(404);
		assertThat(post("/nao-existe/release", "")).hasStatus(404);
	}

	@Test
	void showsTheCurrentStatusWhenItCannotRelease() {
		var number = create();
		var denied = post("/" + number + "/release", "");

		assertThat(denied).hasStatus(409);
		assertThat(denied).bodyJson().extractingPath("$.orderStatus").isEqualTo("aguardando");
	}

	@Test
	void goesFromDecisionToReturn() {
		var number = create();

		assertThat(post("/" + number + "/decision", """
				{"decision": "confirmar", "reason": "Confirmou por telefone"}""")).hasStatus(200);
		var released = post("/" + number + "/release", "");
		assertThat(released).hasStatus(200);
		assertThat(released).bodyJson().extractingPath("$.address.street").isEqualTo("Rua das Flores");
		assertThat(post("/" + number + "/result", """
				{"result": "devolvido", "reason": "recusa"}""")).hasStatus(200);

		var order = get("/" + number);
		assertThat(order).bodyJson().extractingPath("$.status").isEqualTo("devolvido");
		assertThat(order).bodyJson().extractingPath("$.returnReason").isEqualTo("recusa");
		assertThat(order).bodyJson().extractingPath("$.history.length()").isEqualTo(4);
	}

	@Test
	void refusesIncompleteDecisionsAndResults() {
		var number = create();

		assertThat(post("/" + number + "/decision", """
				{"decision": "confirmar"}""")).hasStatus(400);
		assertThat(post("/" + number + "/decision", """
				{"decision": "talvez", "reason": "x"}""")).hasStatus(400);
		assertThat(post("/" + number + "/result", """
				{"result": "devolvido"}""")).hasStatus(400);
		assertThat(post("/" + number + "/result", """
				{"result": "entregue", "reason": "recusa"}""")).hasStatus(400);
	}

	private String create() {
		var number = Orders.number();
		assertThat(post("", ORDER.formatted(number, 15990))).hasStatus(201);
		return number;
	}

	private MvcTestResult get(String path) {
		return mvc.get().uri("/api/orders" + path).header("X-Api-Key", API_KEY).exchange();
	}

	private MvcTestResult post(String path, String body) {
		return mvc.post()
			.uri("/api/orders" + path)
			.header("X-Api-Key", API_KEY)
			.contentType(MediaType.APPLICATION_JSON)
			.content(body)
			.exchange();
	}

}
````

- [ ] **Passo 3: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest='OrderControllerTest,NaportaPropertiesTest'`

Esperado: erro de compilação, `cannot find symbol: class NaportaProperties`.

- [ ] **Passo 4: criar a chave de acesso**

`api/NaportaProperties.java`:

````java
package dev.naporta.api;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties("naporta")
public record NaportaProperties(@NotBlank @Size(min = 32) String apiKey) {

}
````

`api/ApiKeyFilter.java`. A comparação leva o mesmo tempo qualquer que seja o erro, para não dar pistas da chave:

````java
package dev.naporta.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class ApiKeyFilter extends OncePerRequestFilter {

	private final byte[] expected;

	ApiKeyFilter(String apiKey) {
		this.expected = apiKey.getBytes(StandardCharsets.UTF_8);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		var sent = request.getHeader("X-Api-Key");
		if (sent == null || !MessageDigest.isEqual(expected, sent.getBytes(StandardCharsets.UTF_8))) {
			response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
			return;
		}
		chain.doFilter(request, response);
	}

}
````

`api/ApiConfig.java`:

````java
package dev.naporta.api;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ApiConfig {

	@Bean
	FilterRegistrationBean<ApiKeyFilter> apiKeyFilter(NaportaProperties properties) {
		var registration = new FilterRegistrationBean<>(new ApiKeyFilter(properties.apiKey()));
		registration.addUrlPatterns("/api/*");
		return registration;
	}

}
````

Em `NaportaApplication.java`, acrescentar o import e a anotação:

````java
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class NaportaApplication {
````

Em `application.properties`, acrescentar ao fim:

````properties
spring.config.import=optional:file:.env[.properties]
naporta.api-key=${NAPORTA_API_KEY:}
````

`.env.example`:

````
# Gere um valor com: openssl rand -hex 32
NAPORTA_API_KEY=
````

- [ ] **Passo 5: criar as rotas**

`api/DecisionRequest.java`:

````java
package dev.naporta.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record DecisionRequest(@NotNull Decision decision, @NotBlank @Size(max = 200) String reason) {

	enum Decision {

		CONFIRMAR, CANCELAR

	}

}
````

`api/ResultRequest.java`:

````java
package dev.naporta.api;

import dev.naporta.order.OrderStatus;
import dev.naporta.order.ReturnReason;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

record ResultRequest(@NotNull Result result, ReturnReason reason) {

	enum Result {

		ENTREGUE(OrderStatus.ENTREGUE), DEVOLVIDO(OrderStatus.DEVOLVIDO);

		final OrderStatus status;

		Result(OrderStatus status) {
			this.status = status;
		}

	}

	@AssertTrue(message = "informe o motivo apenas quando o pedido foi devolvido")
	public boolean isReasonConsistent() {
		return result == null || (result == Result.DEVOLVIDO) == (reason != null);
	}

}
````

`api/OrderController.java`:

````java
package dev.naporta.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.naporta.order.NewOrder;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderView;
import dev.naporta.order.ReleasedOrder;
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
````

`api/ApiErrors.java`:

````java
package dev.naporta.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.naporta.order.ContentConflictException;
import dev.naporta.order.OrderNotFoundException;
import dev.naporta.order.TransitionDeniedException;

@RestControllerAdvice
class ApiErrors {

	@ExceptionHandler
	ProblemDetail notFound(OrderNotFoundException exception) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Pedido não encontrado.");
	}

	@ExceptionHandler
	ProblemDetail contentConflict(ContentConflictException exception) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"Já existe um pedido com este número e outro conteúdo.");
	}

	@ExceptionHandler
	ProblemDetail denied(TransitionDeniedException exception) {
		var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"A situação atual do pedido não permite esta mudança.");
		problem.setProperty("orderStatus", exception.current());
		return problem;
	}

}
````

- [ ] **Passo 6: rodar e ver passar**

Rodar: `caffeinate -i ./mvnw test`

Esperado: `Tests run: 327, Failures: 0`.

- [ ] **Passo 7: commit**

Conferir antes que `git status` não lista `.env`.

```bash
git add -A && git status --short
git commit -m "Let the shop create, decide, release and close orders over HTTP"
```

---

### Tarefa 7: Conferir fora dos testes

**Arquivos:** nenhum novo.

- [ ] **Passo 1: subir a aplicação**

```bash
echo "NAPORTA_API_KEY=$(openssl rand -hex 32)" > .env
./mvnw spring-boot:run
```

Esperado: o Spring inicia o PostgreSQL do `compose.yaml` e mostra `Started NaportaApplication`.

- [ ] **Passo 2: percorrer um pedido em outro terminal**

```bash
cd ~/dev/naporta && KEY=$(cut -d= -f2 .env) && URL=http://localhost:8080/api/orders
api() { curl -sS -w '\n%{http_code}\n' -H "X-Api-Key: $KEY" -H 'Content-Type: application/json' "$@"; }
api $URL -d '{"number":"P-1","customerName":"Maria","customerPhone":"00900000000","items":[{"description":"Luminária","quantity":1}],"totalCents":15990,"freightOutCents":2350,"freightReturnCents":2350,"address":{"street":"Rua das Flores","streetNumber":"100","district":"Centro","postalCode":"00000-000","city":"Cidade Exemplo","state":"SC"}}'
api -X POST $URL/P-1/release
api $URL/P-1/decision -d '{"decision":"confirmar","reason":"Confirmou por telefone"}'
api -X POST $URL/P-1/release
api $URL/P-1/result -d '{"result":"entregue"}'
curl -sS -o /dev/null -w '%{http_code}\n' $URL/P-1
```

Esperado, na ordem: 201, 409 com `"orderStatus":"aguardando"`, 200, 200 com o endereço, 200 e 401.

- [ ] **Passo 3: conferir que não inicia sem chave**

Parar a aplicação e rodar: `mv .env .env.bak; ./mvnw -q spring-boot:run; mv .env.bak .env`

Esperado: falha no início, citando `naporta.apiKey`.

- [ ] **Passo 4: suíte completa e revisão**

Rodar `caffeinate -i ./mvnw -B verify` e depois `/code-review` no diff da branch. Corrigir os achados confirmados.

- [ ] **Passo 5: mostrar ao Gustavo e pedir o OK para juntar com `main`**

```bash
git checkout main && git merge --no-ff feat/orders-and-api -m "Merge the order rules and shop API"
```

---

## O que fica para as próximas etapas

| Item do desenho | Etapa |
|---|---|
| Fila de mensagens gravada com o pedido, novas tentativas, canal simulado | 2 |
| Lembrete, fim do prazo, disputa entre resposta e prazo | 2 |
| Página do cliente, painel com senha, números do painel | 3 |
| Perfil `demo`, README em inglês, publicação | 4 |
