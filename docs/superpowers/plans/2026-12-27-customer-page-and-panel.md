# Na Porta, etapa 3: página do cliente e painel. Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Objetivo:** o cliente abre o link da mensagem no celular e confirma, corrige o endereço ou cancela. A loja entra em um painel com senha, vê primeiro os pedidos que precisam dela, decide e acompanha quanto as recusas custam.

**Arquitetura:** páginas geradas no servidor, que chamam o mesmo serviço de pedidos das etapas 1 e 2. As telas não têm regra própria de mudança. O painel lê listas e números com SQL direto. O Spring Security separa o painel, com sessão e senha, do resto, sem sessão.

**Tecnologia:** a das etapas anteriores, mais Thymeleaf e Spring Security. Fonte Onest e ícones Lucide, guardados no projeto.

**Documento de origem:** `docs/superpowers/specs/2026-12-27-naporta-v1-design.md`

---

## Antes de começar

- Trabalhar em `~/dev/naporta`, na branch `feat/customer-page-and-panel`, criada a partir de `main`.
- O repositório continua só no computador. Não há PR nem CI nesta etapa, e a junção com `main` é local e só com o OK do Gustavo.
- **O código deste plano já rodou.** Ele foi escrito em um protótipo descartável, tarefa por tarefa, e copiado de lá por um script. Os resultados esperados são os que apareceram no protótipo.
- Antes de qualquer `./mvnw`: `colima start` e `source .local/env.sh` no mesmo terminal. Rodar a suíte com `caffeinate -i`.
- A Tarefa 2 baixa bibliotecas novas, então precisa de internet na primeira rodada.
- Os blocos `diff` têm caminho e contexto completos e podem ser aplicados com `git apply`.
- "Suíte rápida" quer dizer `./mvnw -q test -Dtest='!OrderConcurrencyTest,!ConcurrentJobsTest'`, que deixa de fora as 900 disputas. Elas voltam na suíte completa da Tarefa 6.

## Visual aprovado

Gustavo escolheu em 27/12/2026 a paleta oficial, a partir de três esboços: azul-marinho `#092337` nos textos e no botão principal, cinza-claro `#E1E1DA` nas linhas, azul-acinzentado `#96A9AD` nos textos secundários da versão escura e areia `#E7D5A7` só no que pede atenção. Os outros tons são variações desses quatro, ajustadas para dar leitura. A estrutura segue o Contesta: barra lateral, painéis arredondados e aparência clara e escura.

## Decisões

- **Abrir o link nunca muda o pedido.** Aplicativos de mensagem abrem links sozinhos para mostrar a prévia. Só o envio de um formulário muda algo.
- **Cancelar pede uma segunda tela**, porque não tem volta e um toque errado no celular é comum.
- **A página do cliente não cria sessão nem cookie.** O código do link já é a chave. Sem sessão, também não existe o ataque em que outro site age em nome de quem está logado.
- **O serviço esconde o endereço, e não a tela.** Depois da liberação ou do cancelamento, a página nem recebe o endereço.
- **Clique atrasado recebe explicação.** Se a loja liberou antes, a página responde 409 com a situação atual e um aviso.
- **Rota que ninguém liberou é negada.** Uma página nova precisa entrar na lista de propósito.
- **Fonte e ícones ficam no projeto.** Abrir a página do cliente não avisa nenhum outro serviço, e a política de segurança do navegador (CSP) aceita só o próprio site.
- **O painel não copia as regras.** Os botões aparecem conforme `Transitions`, a tabela da etapa 1.
- **O painel lê com SQL direto.** São telas de leitura, e uma consulta por tela é mais fácil de conferir que carregar pedidos inteiros.

## Acréscimos ao desenho

Os dois primeiros foram mostrados nos esboços aprovados; o terceiro foi decidido neste plano. O desenho foi atualizado junto.

- O histórico do pedido mostra também as mensagens enviadas.
- Pelo painel a loja só confirma ou cancela. Liberar e informar o resultado continuam pela API.
- A segunda tela antes de cancelar.

## Limites desta etapa

- O login não limita tentativas de senha. Antes de expor o painel na internet com dados reais, isso precisa existir.
- Há um único usuário da loja, definido no `.env`.
- As listas não se atualizam sozinhas. A loja recarrega a página.
- Os testes automáticos conferem o conteúdo das páginas, e não a aparência. A Tarefa 7 confere no navegador.

## Arquivos

Código em `src/main/java/dev/naporta/`, páginas em `src/main/resources/templates/`, testes em `src/test/java/dev/naporta/`.

| Arquivo | Responsabilidade |
|---|---|
| `Formats` | Dinheiro, porcentagem, telefone e datas no formato brasileiro |
| `WebSecurity`, `PanelProperties` | Quem entra onde, usuário e senha do painel, cabeçalhos de proteção |
| `WebPages` | Redirecionamentos e página de login |
| `order/CustomerOrder` | O que o cliente pode ver do pedido |
| `confirmation/ConfirmationController` | Página do cliente |
| `panel/PanelController`, `OrderList`, `DecisionForm`, `Timeline` | Listas, pedido aberto e decisão |
| `panel/PanelQueries` | Consultas do painel |
| `messages.properties` | Nomes das situações e avisos dos formulários |
| `templates/fragments`, `error`, `confirmation/*`, `panel/*` | Páginas |
| `static/assets/` | Estilo, ícones, fonte e troca de aparência |

---

### Tarefa 1: Formatos brasileiros em um lugar só

O texto da mensagem já formata dinheiro. As telas precisam do mesmo formato, então ele sai de `MessageTexts` e ganha companhia.

**Arquivos:**
- Criar: `Formats.java`
- Mudar: `message/MessageTexts.java`
- Teste: `FormatsTest.java`

- [ ] **Passo 1: criar a branch e escrever o teste**

```bash
cd ~/dev/naporta && git checkout main && git checkout -b feat/customer-page-and-panel
```

`src/test/java/dev/naporta/FormatsTest.java`:

````java
package dev.naporta;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FormatsTest {

	private static final Instant NOW = Instant.parse("2026-12-27T01:30:00Z");

	private final Formats format = new Formats(Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void writesMoneyInReais() {
		assertThat(format.money(15990)).isEqualTo("R$ 159,90");
		assertThat(format.money(123456789)).isEqualTo("R$ 1.234.567,89");
	}

	@Test
	void writesRatesAndAdmitsWhenThereIsNoData() {
		assertThat(format.percent(9, 98)).isEqualTo("9,2%");
		assertThat(format.percent(0, 98)).isEqualTo("0,0%");
		assertThat(format.percent(0, 0)).isEqualTo("sem dados");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "00900000000|(00) 90000-0000", "0030000000|(00) 3000-0000",
			"+5500900000000|+5500900000000" })
	void writesBrazilianPhones(String phone, String expected) {
		assertThat(format.phone(phone)).isEqualTo(expected);
	}

	@Test
	void writesMomentsInBrasiliaTime() {
		assertThat(format.moment(NOW)).isEqualTo("26/12/2026, 22:30");
	}

	@ParameterizedTest
	@CsvSource({ "PT59S,agora", "PT1M,há 1 min", "PT59M,há 59 min", "PT1H,há 1 h", "PT23H59M,há 23 h", "PT24H,há 1 dia",
			"PT72H,há 3 dias" })
	void writesHowLongAgo(Duration ago, String expected) {
		assertThat(format.since(NOW.minus(ago))).isEqualTo(expected);
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=FormatsTest`

Esperado: erro de compilação, porque `Formats` não existe.

- [ ] **Passo 3: implementar**

Sem nenhum pedido encerrado não existe taxa, e a tela diz "sem dados" em vez de um 0% que pareceria um bom resultado.

`src/main/java/dev/naporta/Formats.java`:

````java
package dev.naporta;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

@Component("format")
public class Formats {

	private static final Locale BRAZIL = Locale.of("pt", "BR");

	private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm")
		.withZone(ZoneId.of("America/Sao_Paulo"));

	private final Clock clock;

	Formats(Clock clock) {
		this.clock = clock;
	}

	public String money(long cents) {
		return NumberFormat.getCurrencyInstance(BRAZIL).format(BigDecimal.valueOf(cents, 2)).replace('\u00a0', ' ');
	}

	public String percent(long part, long whole) {
		return whole == 0 ? "sem dados" : String.format(BRAZIL, "%.1f%%", 100.0 * part / whole);
	}

	public String phone(String phone) {
		return switch (phone.length()) {
			case 10 -> phone.replaceFirst("(\\d{2})(\\d{4})(\\d{4})", "($1) $2-$3");
			case 11 -> phone.replaceFirst("(\\d{2})(\\d{5})(\\d{4})", "($1) $2-$3");
			default -> phone;
		};
	}

	public String moment(Instant at) {
		return MOMENT.format(at);
	}

	public String since(Instant at) {
		var ago = Duration.between(at, clock.instant());
		if (ago.toMinutes() < 1) {
			return "agora";
		}
		if (ago.toHours() < 1) {
			return "há %d min".formatted(ago.toMinutes());
		}
		if (ago.toDays() < 1) {
			return "há %d h".formatted(ago.toHours());
		}
		return ago.toDays() == 1 ? "há 1 dia" : "há %d dias".formatted(ago.toDays());
	}

}
````

Em `src/main/java/dev/naporta/message/MessageTexts.java`:

````diff
--- a/src/main/java/dev/naporta/message/MessageTexts.java
+++ b/src/main/java/dev/naporta/message/MessageTexts.java
@@ -1,28 +1,26 @@
 package dev.naporta.message;
 
-import java.math.BigDecimal;
-import java.text.NumberFormat;
-import java.util.Locale;
-
 import org.springframework.stereotype.Component;
 
+import dev.naporta.Formats;
 import dev.naporta.StoreProperties;
 import dev.naporta.order.OrderContact;
 
 @Component
 class MessageTexts {
 
-	private static final Locale BRAZIL = Locale.of("pt", "BR");
-
 	private final StoreProperties store;
 
-	MessageTexts(StoreProperties store) {
+	private final Formats format;
+
+	MessageTexts(StoreProperties store, Formats format) {
 		this.store = store;
+		this.format = format;
 	}
 
 	String confirmation(OrderContact order) {
 		return "Olá, %s! Aqui é a %s. Recebemos o pedido %s, de %s, para pagar na entrega. Confirme, corrija o endereço ou cancele: %s"
-			.formatted(order.customerName(), store.name(), order.number(), money(order.totalCents()), link(order));
+			.formatted(order.customerName(), store.name(), order.number(), format.money(order.totalCents()), link(order));
 	}
 
 	String reminder(OrderContact order) {
@@ -34,8 +32,4 @@ class MessageTexts {
 		return store.publicUrl() + "/c/" + order.token();
 	}
 
-	private static String money(long cents) {
-		return NumberFormat.getCurrencyInstance(BRAZIL).format(BigDecimal.valueOf(cents, 2)).replace('\u00a0', ' ');
-	}
-
 }
````

- [ ] **Passo 4: rodar a suíte rápida e ver passar**

Esperado: 74 testes, nenhuma falha.

- [ ] **Passo 5: commit**

```bash
git add -A && git commit -m "Format money, dates and phones in one place"
```

---

### Tarefa 2: Controle de acesso e base visual

**Arquivos:**
- Criar: `WebSecurity.java`, `PanelProperties.java`, `WebPages.java`, `templates/fragments.html`, `templates/error.html`, `templates/panel/login.html`, `static/assets/app.css`, `icons.svg`, `theme.js`, `onest.woff2`, `onest-LICENSE.txt`
- Mudar: `pom.xml`, `application.properties`, `.env.example`, `.env` (fora do git)
- Teste: `WebSecurityTest.java`, `IntegrationTest.java`

- [ ] **Passo 1: acrescentar as dependências e escrever os testes**

Em `pom.xml`:

````diff
--- a/pom.xml
+++ b/pom.xml
@@ -20,6 +20,14 @@
 			<groupId>org.springframework.boot</groupId>
 			<artifactId>spring-boot-starter-webmvc</artifactId>
 		</dependency>
+		<dependency>
+			<groupId>org.springframework.boot</groupId>
+			<artifactId>spring-boot-starter-thymeleaf</artifactId>
+		</dependency>
+		<dependency>
+			<groupId>org.springframework.boot</groupId>
+			<artifactId>spring-boot-starter-security</artifactId>
+		</dependency>
 		<dependency>
 			<groupId>org.springframework.boot</groupId>
 			<artifactId>spring-boot-starter-validation</artifactId>
@@ -52,6 +60,11 @@
 			<artifactId>spring-boot-starter-webmvc-test</artifactId>
 			<scope>test</scope>
 		</dependency>
+		<dependency>
+			<groupId>org.springframework.boot</groupId>
+			<artifactId>spring-boot-starter-security-test</artifactId>
+			<scope>test</scope>
+		</dependency>
 		<dependency>
 			<groupId>org.springframework.boot</groupId>
 			<artifactId>spring-boot-starter-data-jpa-test</artifactId>
````

Em `src/test/java/dev/naporta/IntegrationTest.java`:

````diff
--- a/src/test/java/dev/naporta/IntegrationTest.java
+++ b/src/test/java/dev/naporta/IntegrationTest.java
@@ -6,11 +6,14 @@ import org.springframework.context.annotation.Import;
 
 import dev.naporta.message.RecordingChannel;
 
-@SpringBootTest(properties = { "naporta.api-key=" + IntegrationTest.API_KEY, "naporta.scheduling.enabled=false" })
+@SpringBootTest(properties = { "naporta.api-key=" + IntegrationTest.API_KEY, "naporta.scheduling.enabled=false",
+		"naporta.panel.username=loja", "naporta.panel.password=" + IntegrationTest.PANEL_PASSWORD })
 @AutoConfigureMockMvc
 @Import({ TestcontainersConfiguration.class, TestClock.class, RecordingChannel.class })
 public abstract class IntegrationTest {
 
 	protected static final String API_KEY = "test-key-test-key-test-key-test-key";
 
+	protected static final String PANEL_PASSWORD = "senha-de-teste";
+
 }
````

`src/test/java/dev/naporta/WebSecurityTest.java`:

````java
package dev.naporta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class WebSecurityTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@ParameterizedTest
	@ValueSource(strings = { "/panel", "/panel/orders", "/panel/orders/P-1", "/panel/anything" })
	void asksForLoginBeforeShowingThePanel(String path) {
		assertThat(mvc.get().uri(path)).hasStatus3xxRedirection().redirectedUrl().endsWith("/panel/login");
	}

	@Test
	void showsTheLoginPageToAnyone() {
		assertThat(mvc.get().uri("/panel/login")).hasStatusOk()
			.bodyText()
			.contains("name=\"username\"", "name=\"password\"", "name=\"_csrf\"");
	}

	@Test
	void letsTheShopInWithTheRightPassword() {
		assertThat(login(PANEL_PASSWORD)).hasRedirectedUrl("/panel/orders");
	}

	@Test
	void keepsOutTheWrongPassword() {
		assertThat(login("outra-senha-qualquer")).hasRedirectedUrl("/panel/login?error");
	}

	@Test
	void refusesFormsSentByAnotherSite() {
		assertThat(mvc.post().uri("/panel/login").param("username", "loja").param("password", PANEL_PASSWORD))
			.hasStatus(403);
		assertThat(mvc.post().uri("/panel/orders/P-1/decision").with(user("loja"))).hasStatus(403);
		assertThat(mvc.post().uri("/panel/logout").with(user("loja"))).hasStatus(403);
	}

	@Test
	void logsOut() {
		assertThat(mvc.post().uri("/panel/logout").with(user("loja")).with(csrf()))
			.hasRedirectedUrl("/panel/login?logout");
	}

	@Test
	void deniesRoutesNobodyOpened() {
		assertThat(mvc.get().uri("/actuator")).hasStatus(403);
	}

	@ParameterizedTest
	@ValueSource(strings = { "/panel/login", "/assets/app.css" })
	void sendsProtectiveHeaders(String path) {
		var headers = mvc.get().uri(path).exchange().getResponse();

		assertThat(headers.getHeader("Content-Security-Policy")).contains("default-src 'self'",
				"frame-ancestors 'none'");
		assertThat(headers.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
		assertThat(headers.getHeader("X-Robots-Tag")).isEqualTo("noindex, nofollow");
		assertThat(headers.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
	}

	@ParameterizedTest
	@CsvSource({ "'',uma-senha-comprida,false", "loja,'',false", "loja,curta,false", "loja,uma-senha-comprida,true" })
	void startsOnlyWithAUserAndAStrongPassword(String username, String password, boolean starts) {
		new ApplicationContextRunner().withUserConfiguration(Settings.class)
			.withPropertyValues("naporta.panel.username=" + username, "naporta.panel.password=" + password)
			.run(context -> assertThat(context.getStartupFailure() == null).isEqualTo(starts));
	}

	private MvcTestResult login(String password) {
		return mvc.post()
			.uri("/panel/login")
			.param("username", "loja")
			.param("password", password)
			.with(csrf())
			.exchange();
	}

	@EnableConfigurationProperties(PanelProperties.class)
	static class Settings {

	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=WebSecurityTest`

Esperado: erro de compilação, porque `PanelProperties` não existe.

- [ ] **Passo 3: criar as regras de acesso**

A senha tem no máximo 72 caracteres porque o bcrypt, que a embaralha, não aceita mais que 72 bytes.

`src/main/java/dev/naporta/PanelProperties.java`:

````java
package dev.naporta;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties("naporta.panel")
record PanelProperties(@NotBlank String username, @NotBlank @Size(min = 12, max = 72) String password) {

}
````

`src/main/java/dev/naporta/WebSecurity.java`:

````java
package dev.naporta;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

@Configuration(proxyBeanMethods = false)
class WebSecurity {

	private static final String ONLY_THIS_SITE = "default-src 'self'; form-action 'self'; base-uri 'none'; object-src 'none'; frame-ancestors 'none'";

	@Bean
	@Order(1)
	SecurityFilterChain panel(HttpSecurity http) throws Exception {
		return http.securityMatcher("/panel/**")
			.authorizeHttpRequests(requests -> requests.anyRequest().authenticated())
			.formLogin(login -> login.loginPage("/panel/login").defaultSuccessUrl("/panel/orders").permitAll())
			.logout(logout -> logout.logoutUrl("/panel/logout").logoutSuccessUrl("/panel/login?logout").permitAll())
			.headers(WebSecurity::protect)
			.build();
	}

	@Bean
	@Order(2)
	SecurityFilterChain open(HttpSecurity http) throws Exception {
		return http
			.authorizeHttpRequests(requests -> requests.requestMatchers("/", "/api/**", "/c/**", "/assets/**", "/error")
				.permitAll()
				.anyRequest()
				.denyAll())
			.csrf(AbstractHttpConfigurer::disable)
			.requestCache(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.headers(WebSecurity::protect)
			.build();
	}

	@Bean
	UserDetailsService shop(PanelProperties panel) {
		var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
		return new InMemoryUserDetailsManager(
				User.withUsername(panel.username()).password(encoder.encode(panel.password())).roles("LOJA").build());
	}

	private static void protect(HeadersConfigurer<HttpSecurity> headers) {
		headers.contentSecurityPolicy(policy -> policy.policyDirectives(ONLY_THIS_SITE))
			.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
			.addHeaderWriter(new StaticHeadersWriter("X-Robots-Tag", "noindex, nofollow"));
	}

}
````

`src/main/java/dev/naporta/WebPages.java`:

````java
package dev.naporta;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class WebPages implements WebMvcConfigurer {

	@Override
	public void addViewControllers(ViewControllerRegistry registry) {
		registry.addRedirectViewController("/", "/panel/orders");
		registry.addRedirectViewController("/panel", "/panel/orders");
		registry.addViewController("/panel/login").setViewName("panel/login");
	}

}
````

Em `src/main/resources/application.properties`:

````diff
--- a/src/main/resources/application.properties
+++ b/src/main/resources/application.properties
@@ -6,6 +6,8 @@ spring.jackson.datatype.enum.write-enums-to-lowercase=true
 spring.jackson.mapper.accept-case-insensitive-enums=true
 spring.config.import=optional:file:.env[.properties]
 naporta.api-key=${NAPORTA_API_KEY:}
+naporta.panel.username=${NAPORTA_PANEL_USERNAME:}
+naporta.panel.password=${NAPORTA_PANEL_PASSWORD:}
 spring.jackson.datatype.enum.fail-on-numbers-for-enums=true
 spring.jackson.deserialization.accept-float-as-int=false
 spring.web.locale=pt_BR
@@ -19,3 +21,5 @@ naporta.deadlines.expire-after=24h
 naporta.scheduling.enabled=true
 naporta.scheduling.messages-every=5s
 naporta.scheduling.deadlines-every=1m
+server.servlet.session.cookie.same-site=lax
+spring.web.resources.cache.cachecontrol.no-cache=true
````

- [ ] **Passo 4: configurar usuário e senha locais**

Em `.env.example`:

````diff
--- a/.env.example
+++ b/.env.example
@@ -1,2 +1,5 @@
 # Gere um valor com: openssl rand -hex 32
 NAPORTA_API_KEY=
+NAPORTA_PANEL_USERNAME=loja
+# De 12 a 72 caracteres. Gere um valor com: openssl rand -hex 16
+NAPORTA_PANEL_PASSWORD=
````

O `.env` não vai para o git. O comando gera a senha sem mostrá-la na tela.

```bash
printf 'NAPORTA_PANEL_USERNAME=loja\nNAPORTA_PANEL_PASSWORD=%s\n' "$(openssl rand -hex 16)" >> .env
git check-ignore .env
```

Esperado: `.env`.

- [ ] **Passo 5: baixar a fonte**

```bash
F=$(mktemp -d) && curl -sS https://registry.npmjs.org/@fontsource-variable/onest/-/onest-6.0.1.tgz | tar xz -C "$F"
mkdir -p src/main/resources/static/assets
cp "$F/package/files/onest-latin-wght-normal.woff2" src/main/resources/static/assets/onest.woff2
cp "$F/package/LICENSE" src/main/resources/static/assets/onest-LICENSE.txt
shasum -a 256 src/main/resources/static/assets/onest.woff2
```

Esperado: `68263d3805f0a5b63187355d6294831fcbbc07d9df0b4c0f55400ea7718654ea`. Se vier outro valor, parar e conferir a origem.

- [ ] **Passo 6: criar a base visual**

`src/main/resources/static/assets/app.css`:

````css
@font-face {
	font-family: Onest;
	src: url(onest.woff2) format('woff2');
	font-weight: 100 900;
	font-display: swap;
}

:root {
	color-scheme: light dark;
	--bg: light-dark(#f5f5f2, #061824);
	--panel: light-dark(#ffffff, #092337);
	--line: light-dark(#e1e1da, #1c3d54);
	--field: light-dark(#768b91, #6d8995);
	--ink: light-dark(#092337, #e9e9e4);
	--muted: light-dark(#51656f, #96a9ad);
	--primary: light-dark(#092337, #e7d5a7);
	--on-primary: light-dark(#ffffff, #092337);
	--attention: #e7d5a7;
	--on-attention: #092337;
	--soft: light-dark(#dfe6e7, #1c3d54);
	--shadow: 0 1px 2px rgb(9 35 55 / 0.06);
}

:root[data-theme='light'] {
	color-scheme: light;
}

:root[data-theme='dark'] {
	color-scheme: dark;
}

* {
	box-sizing: border-box;
	margin: 0;
	padding: 0;
}

body {
	background: var(--bg);
	color: var(--ink);
	font: 400 0.9375rem/1.5 Onest, system-ui, sans-serif;
	-webkit-font-smoothing: antialiased;
	overflow-wrap: break-word;
}

a {
	color: inherit;
}

ul,
ol {
	list-style: none;
}

h1 {
	font-size: 1.5rem;
	font-weight: 600;
	letter-spacing: -0.02em;
	line-height: 1.25;
	text-wrap: balance;
}

h2 {
	font-size: 0.9375rem;
	font-weight: 600;
}

small,
.muted {
	color: var(--muted);
}

small {
	font-size: 0.8125rem;
}

:focus-visible {
	outline: 2px solid var(--ink);
	outline-offset: 2px;
}

.icon {
	flex: none;
	width: 1.125rem;
	height: 1.125rem;
	fill: none;
	stroke: currentColor;
	stroke-width: 1.75;
	stroke-linecap: round;
	stroke-linejoin: round;
}

.card {
	padding: 1.125rem 1.25rem;
	border: 1px solid var(--line);
	border-radius: 0.875rem;
	background: var(--panel);
	box-shadow: var(--shadow);
}

.button {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 0.5rem;
	width: 100%;
	min-height: 2.75rem;
	padding: 0.5rem 1rem;
	border: 1px solid var(--field);
	border-radius: 0.625rem;
	background: none;
	color: var(--ink);
	font: inherit;
	font-weight: 550;
	text-decoration: none;
	cursor: pointer;
}

.button:hover {
	border-color: var(--ink);
}

.button.primary {
	border-color: var(--primary);
	background: var(--primary);
	color: var(--on-primary);
}

.button.primary:hover {
	opacity: 0.9;
}

.button.quiet {
	border-color: transparent;
}

.button.quiet:hover {
	text-decoration: underline;
}

.field {
	display: grid;
	gap: 0.25rem;
}

.field label {
	font-size: 0.875rem;
	font-weight: 550;
}

.field input,
.field textarea {
	width: 100%;
	padding: 0.625rem 0.75rem;
	border: 1px solid var(--field);
	border-radius: 0.625rem;
	background: var(--panel);
	color: var(--ink);
	font: inherit;
	font-size: 1rem;
}

.field textarea {
	resize: vertical;
}

.field [aria-invalid='true'] {
	border-color: var(--ink);
	border-width: 2px;
}

.problem {
	font-size: 0.875rem;
	font-weight: 550;
}

.notice {
	padding: 0.75rem 1rem;
	border-radius: 0.625rem;
	background: var(--attention);
	color: var(--on-attention);
	font-weight: 500;
}

.pill {
	display: inline-block;
	white-space: nowrap;
	padding: 0.125rem 0.625rem;
	border-radius: 1rem;
	background: var(--soft);
	font-size: 0.8125rem;
	font-weight: 500;
}

.pill.attention {
	background: var(--attention);
	color: var(--on-attention);
}

.brand {
	display: flex;
	align-items: center;
	gap: 0.625rem;
	font-size: 1.125rem;
	font-weight: 650;
	letter-spacing: -0.02em;
}

.brand .icon {
	width: 1.375rem;
	height: 1.375rem;
}

.customer,
.single {
	display: flex;
	flex-direction: column;
	gap: 1rem;
	width: 100%;
	max-width: 26rem;
	min-height: 100dvh;
	margin: 0 auto;
	padding: 1.75rem 1.25rem 1.25rem;
}

.single {
	justify-content: center;
	gap: 1.25rem;
}

.single form,
.customer form {
	display: grid;
	gap: 1rem;
}

.customer header {
	display: grid;
	grid-template-columns: minmax(0, 1fr);
	gap: 0.375rem;
}

.customer .button {
	min-height: 3.25rem;
	font-size: 1rem;
}

.customer .actions {
	display: grid;
	gap: 0.625rem;
	margin-top: auto;
	padding-top: 1rem;
}

.done {
	display: grid;
	place-items: center;
	width: 3.25rem;
	height: 3.25rem;
	margin-bottom: 0.625rem;
	border-radius: 50%;
	background: var(--attention);
	color: var(--on-attention);
}

.done .icon {
	width: 1.625rem;
	height: 1.625rem;
}

.between {
	display: flex;
	justify-content: space-between;
	gap: 0.75rem;
}

.total {
	margin-top: 0.75rem;
	padding-top: 0.75rem;
	border-top: 1px solid var(--line);
	font-size: 1.0625rem;
	font-weight: 600;
}

.between .link {
	font-size: 0.875rem;
	font-weight: 550;
	text-underline-offset: 3px;
}

.pair {
	display: grid;
	grid-template-columns: 1fr 1fr;
	gap: 1rem;
}

.shell {
	display: grid;
	grid-template-columns: 15.5rem minmax(0, 1fr);
	min-height: 100vh;
}

.sidebar {
	position: sticky;
	top: 0;
	display: flex;
	flex-direction: column;
	gap: 1.375rem;
	height: 100vh;
	padding: 1.25rem 0.75rem;
	border-right: 1px solid var(--line);
}

.sidebar .brand,
.sidebar nav small {
	padding: 0 0.625rem;
}

.sidebar nav,
.sidebar .foot {
	display: grid;
	gap: 0.125rem;
}

.sidebar .foot {
	margin-top: auto;
}

.item {
	display: flex;
	align-items: center;
	gap: 0.625rem;
	width: 100%;
	padding: 0.5rem 0.625rem;
	border: 0;
	border-radius: 0.5rem;
	background: none;
	color: var(--muted);
	font: inherit;
	font-size: 0.875rem;
	text-decoration: none;
	cursor: pointer;
}

.item[hidden] {
	display: none;
}

.item:hover {
	color: var(--ink);
}

.item b {
	margin-left: auto;
	font-weight: 500;
	font-variant-numeric: tabular-nums;
}

.item[aria-current] {
	background: var(--panel);
	box-shadow: var(--shadow), inset 0 0 0 1px var(--line);
	color: var(--ink);
	font-weight: 550;
}

.item.attention b {
	padding: 0 0.5rem;
	border-radius: 1rem;
	background: var(--attention);
	color: var(--on-attention);
}

.content {
	display: grid;
	align-content: start;
	gap: 1.25rem;
	max-width: 72rem;
	padding: 1.75rem 2rem;
}

.heading {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	gap: 0.75rem;
}

.numbers {
	display: grid;
	grid-template-columns: repeat(4, 1fr);
	padding: 0;
	overflow: hidden;
}

.numbers > div {
	padding: 1rem 1.25rem;
	box-shadow: -1px -1px 0 var(--line);
}

.numbers dd:first-of-type {
	font-size: 1.5rem;
	font-weight: 600;
	letter-spacing: -0.02em;
	line-height: 1.35;
}

.numbers dt,
.numbers dd:last-of-type {
	color: var(--muted);
	font-size: 0.8125rem;
}

.table {
	padding: 0;
	overflow-x: auto;
}

table {
	width: 100%;
	border-collapse: collapse;
	font-size: 0.875rem;
}

th {
	color: var(--muted);
	font-size: 0.8125rem;
	font-weight: 450;
	text-align: left;
}

th,
td {
	padding: 0.75rem 1.25rem;
}

td {
	border-top: 1px solid var(--line);
}

td:nth-child(2) {
	min-width: 12rem;
	overflow-wrap: anywhere;
}

td a {
	font-weight: 550;
	text-underline-offset: 3px;
}

td small {
	display: block;
}

.nowrap {
	white-space: nowrap;
}

.end {
	text-align: right;
	white-space: nowrap;
	font-variant-numeric: tabular-nums;
}

.empty {
	padding: 2.5rem 1.25rem;
	color: var(--muted);
	text-align: center;
}

.pages {
	display: flex;
	justify-content: space-between;
}

.columns {
	display: grid;
	grid-template-columns: minmax(0, 1fr) 19rem;
	align-items: start;
	gap: 1.25rem;
}

.stack,
.stack form {
	display: grid;
	gap: 1.25rem;
}

.stack form {
	gap: 0.75rem;
}

.facts {
	display: grid;
	grid-template-columns: 6.5rem minmax(0, 1fr);
	gap: 0.5rem 0.75rem;
	margin-top: 0.75rem;
	font-size: 0.875rem;
}

.facts dt {
	color: var(--muted);
}

.timeline {
	display: grid;
	gap: 1rem;
	margin-top: 0.875rem;
	font-size: 0.875rem;
}

.timeline li {
	display: grid;
	grid-template-columns: 0.625rem minmax(0, 1fr) auto;
	gap: 0.75rem;
}

.timeline li::before {
	width: 0.625rem;
	height: 0.625rem;
	margin-top: 0.375rem;
	border-radius: 50%;
	background: var(--field);
	content: '';
}

.timeline li:last-child::before {
	background: var(--attention);
	box-shadow: 0 0 0 1px var(--ink);
}

.timeline small {
	display: block;
}

@media (max-width: 56rem) {
	.shell,
	.columns {
		grid-template-columns: minmax(0, 1fr);
	}

	.shell {
		align-content: start;
	}

	.sidebar {
		position: static;
		gap: 0.75rem;
		height: auto;
		border-right: 0;
		border-bottom: 1px solid var(--line);
	}

	.sidebar .foot {
		grid-template-columns: 1fr 1fr;
		margin-top: 0;
	}

	.content {
		padding: 1.25rem 1rem;
	}

	.numbers {
		grid-template-columns: 1fr 1fr;
	}
}

@media (max-width: 40rem) {
	thead {
		display: none;
	}

	tr {
		display: grid;
		grid-template:
			'number total' auto
			'customer since' auto
			'status status' auto / minmax(0, 1fr) auto;
		gap: 0.375rem 1rem;
		padding: 0.875rem 1.25rem;
	}

	tr + tr {
		border-top: 1px solid var(--line);
	}

	td {
		padding: 0;
		border: 0;
	}

	td:nth-child(1) {
		grid-area: number;
	}

	td:nth-child(2) {
		grid-area: customer;
		min-width: 0;
	}

	td:nth-child(3) {
		grid-area: status;
	}

	td:nth-child(4) {
		grid-area: total;
	}

	td:nth-child(5) {
		grid-area: since;
	}
}
````

`src/main/resources/static/assets/icons.svg`:

````xml
<svg xmlns="http://www.w3.org/2000/svg">
	<!-- Lucide 1.96.0, https://lucide.dev, ISC License, Copyright (c) Lucide Icons and Contributors -->
	<symbol id="package-check" viewBox="0 0 24 24">
		<path d="M12 22V12"/>
		<path d="m16 17 2 2 4-4"/>
		<path d="M21 11.127V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.729l7 4a2 2 0 0 0 2 .001l1.32-.753"/>
		<path d="M3.29 7 12 12l8.71-5"/>
		<path d="m7.5 4.27 8.997 5.148"/>
	</symbol>
	<symbol id="circle-question-mark" viewBox="0 0 24 24">
		<circle cx="12" cy="12" r="10"/>
		<path d="M9 9.5a3 2.5 0 0 1 6 0c0 2-2 2-3 3.5"/>
		<path d="M12 17h.01"/>
	</symbol>
	<symbol id="clock" viewBox="0 0 24 24">
		<circle cx="12" cy="12" r="10"/>
		<path d="M12 6v6l4 2"/>
	</symbol>
	<symbol id="check" viewBox="0 0 24 24">
		<path d="M20 6 9 17l-5-5"/>
	</symbol>
	<symbol id="truck" viewBox="0 0 24 24">
		<path d="M14 18V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v11a1 1 0 0 0 1 1h2"/>
		<path d="M15 18H9"/>
		<path d="M19 18h2a1 1 0 0 0 1-1v-3.65a1 1 0 0 0-.22-.624l-3.48-4.35A1 1 0 0 0 17.52 8H14"/>
		<circle cx="17" cy="18" r="2"/>
		<circle cx="7" cy="18" r="2"/>
	</symbol>
	<symbol id="archive" viewBox="0 0 24 24">
		<rect width="20" height="5" x="2" y="3" rx="1"/>
		<path d="M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8"/>
		<path d="M10 12h4"/>
	</symbol>
	<symbol id="sun-moon" viewBox="0 0 24 24">
		<path d="M12 2v2"/>
		<path d="M14.837 16.385a6 6 0 1 1-7.223-7.222c.624-.147.97.66.715 1.248a4 4 0 0 0 5.26 5.259c.589-.255 1.396.09 1.248.715"/>
		<path d="M16 12a4 4 0 0 0-4-4"/>
		<path d="m19 5-1.256 1.256"/>
		<path d="M20 12h2"/>
	</symbol>
	<symbol id="log-out" viewBox="0 0 24 24">
		<path d="m16 17 5-5-5-5"/>
		<path d="M21 12H9"/>
		<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/>
	</symbol>
	<symbol id="arrow-left" viewBox="0 0 24 24">
		<path d="m12 19-7-7 7-7"/>
		<path d="M19 12H5"/>
	</symbol>
</svg>
````

`src/main/resources/static/assets/theme.js`:

````js
const root = document.documentElement;
root.dataset.theme = localStorage.getItem('theme') ?? '';

addEventListener('DOMContentLoaded', () => {
	const toggle = document.querySelector('[data-toggle-theme]');
	toggle?.removeAttribute('hidden');
	toggle?.addEventListener('click', () => {
		const dark = getComputedStyle(root).colorScheme === 'dark'
			|| (root.dataset.theme === '' && matchMedia('(prefers-color-scheme: dark)').matches);
		root.dataset.theme = dark ? 'light' : 'dark';
		localStorage.setItem('theme', root.dataset.theme);
	});
});
````

`src/main/resources/templates/fragments.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:fragment="head(title)">
	<meta charset="utf-8">
	<meta name="viewport" content="width=device-width, initial-scale=1">
	<title th:text="${title}"></title>
	<link rel="stylesheet" th:href="@{/assets/app.css}">
	<script th:src="@{/assets/theme.js}"></script>
</head>
<body>
<svg th:fragment="icon(name)" class="icon" aria-hidden="true"><use th:href="@{/assets/icons.svg} + '#' + ${name}"/></svg>
</body>
</html>
````

`src/main/resources/templates/error.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head('Na Porta')}"></head>
<body>
<main class="single" th:switch="${status}">
	<th:block th:case="404">
		<h1>Não encontramos esta página</h1>
		<p class="muted">Confira se o endereço foi copiado inteiro.</p>
	</th:block>
	<th:block th:case="403">
		<h1>Esta página não está disponível</h1>
		<p class="muted">Se você estava no painel, volte e tente de novo.</p>
	</th:block>
	<th:block th:case="*">
		<h1>Algo deu errado</h1>
		<p class="muted">Tente de novo em alguns minutos.</p>
	</th:block>
</main>
</body>
</html>
````

`src/main/resources/templates/panel/login.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head('Entrar no Na Porta')}"></head>
<body>
<main class="single">
	<div class="brand"><svg th:replace="~{fragments :: icon('package-check')}"></svg> Na Porta</div>
	<h1>Entrar no painel da loja</h1>
	<p class="notice" role="alert" th:if="${param.error}">Usuário ou senha incorretos.</p>
	<p class="notice" role="status" th:if="${param.logout}">Você saiu do painel.</p>
	<form class="card" method="post" th:action="@{/panel/login}">
		<div class="field">
			<label for="username">Usuário</label>
			<input id="username" name="username" autocomplete="username" autocapitalize="none" required autofocus>
		</div>
		<div class="field">
			<label for="password">Senha</label>
			<input id="password" name="password" type="password" autocomplete="current-password" required>
		</div>
		<button class="button primary">Entrar</button>
	</form>
</main>
</body>
</html>
````

- [ ] **Passo 7: rodar a suíte rápida e ver passar**

Esperado: 90 testes, nenhuma falha. Os testes da API da etapa 1 continuam passando sem mudança.

- [ ] **Passo 8: commit**

```bash
git add -A && git status --short | grep -c '\.env$'
git commit -m "Put the panel behind a login and deny routes nobody opened"
```

Esperado: `0` na contagem, ou seja, o `.env` não entrou.

---

### Tarefa 3: O cliente vê o pedido

**Arquivos:**
- Criar: `order/CustomerOrder.java`, `confirmation/ConfirmationController.java`, `templates/confirmation/order.html`, `cancel.html`, `address.html`
- Mudar: `order/OrderRepository.java`, `order/OrderService.java`, `api/ApiErrors.java`
- Teste: `confirmation/ViewOrderTest.java`, `order/Orders.java`

- [ ] **Passo 1: escrever os testes**

Em `src/test/java/dev/naporta/order/Orders.java`:

````diff
--- a/src/test/java/dev/naporta/order/Orders.java
+++ b/src/test/java/dev/naporta/order/Orders.java
@@ -19,7 +19,15 @@ public final class Orders {
 	}
 
 	public static NewOrder order(String number, long totalCents) {
-		return new NewOrder(number, "Maria", "00900000000", List.of(new OrderItem("Luminária de mesa", 1)), totalCents,
+		return order(number, "Maria", totalCents);
+	}
+
+	public static NewOrder orderFrom(String number, String customerName) {
+		return order(number, customerName, 15990L);
+	}
+
+	private static NewOrder order(String number, String customerName, long totalCents) {
+		return new NewOrder(number, customerName, "00900000000", List.of(new OrderItem("Luminária de mesa", 1)), totalCents,
 				2350L, 2350L,
 				new Address("Rua das Flores", "100", null, "Centro", "00000-000", "Cidade Exemplo", "SC"));
 	}
````

`src/test/java/dev/naporta/confirmation/ViewOrderTest.java`:

````java
package dev.naporta.confirmation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.naporta.IntegrationTest;
import dev.naporta.message.Messages;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;

class ViewOrderTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private OrderService orders;

	@Autowired
	private JdbcClient jdbc;

	private String number;

	private String token;

	@BeforeEach
	void createOrder() {
		number = Orders.number();
		orders.create(Orders.order(number));
		token = new Messages(jdbc).of(number).getFirst().token();
	}

	@Test
	void showsWhatTheCustomerNeedsToDecide() {
		assertThat(open("")).hasStatusOk()
			.bodyText()
			.contains("Loja Exemplo", "Maria, confirma seu pedido?", "Luminária de mesa", "R$ 159,90",
					"Rua das Flores, 100", "Cidade Exemplo, SC", "Confirmar pedido");
	}

	@Test
	void neverChangesTheOrderWhenOpened() {
		for (var path : new String[] { "", "/cancel", "/address", "/confirm" }) {
			open(path);
			mvc.method(HttpMethod.HEAD).uri("/c/" + token + path).exchange();
		}

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.AGUARDANDO);
		assertThat(orders.view(number).history()).hasSize(1);
	}

	@Test
	void fillsTheFormWithTheCurrentAddress() {
		assertThat(open("/address")).hasStatusOk()
			.bodyText()
			.contains("value=\"Rua das Flores\"", "value=\"100\"", "value=\"Centro\"", "value=\"00000-000\"",
					"Cidade Exemplo, SC");
	}

	@Test
	void asksBeforeCanceling() {
		assertThat(open("/cancel")).hasStatusOk().bodyText().contains("Cancelar o pedido?", "Sim, cancelar");
	}

	@Test
	void hidesTheAddressAfterTheRelease() {
		orders.confirmByCustomer(token);
		assertThat(open("")).bodyText().contains("Pedido confirmado", "Rua das Flores", "Cancelar pedido");

		orders.release(number);
		assertThat(open("")).hasStatusOk()
			.bodyText()
			.contains("Pedido liberado para envio", "R$ 159,90")
			.doesNotContain("Rua das Flores", "00000-000", "<form", "Cancelar", "Corrigir");
	}

	@Test
	void hidesTheAddressAfterCanceling() {
		orders.cancelByCustomer(token);

		assertThat(open("")).bodyText()
			.contains("Pedido cancelado")
			.doesNotContain("Rua das Flores", "<form", "Corrigir");
	}

	@ParameterizedTest
	@ValueSource(strings = { "/cancel", "/address" })
	void goesBackToTheOrderWhenItCannotChangeAnymore(String path) {
		orders.confirmByCustomer(token);
		orders.release(number);

		assertThat(open(path)).hasRedirectedUrl("/c/" + token);
	}

	@Test
	void answersInHtmlWhenTheLinkDoesNotExist() {
		assertThat(mvc.get().uri("/c/codigo-inventado")).hasStatus(404)
			.hasContentTypeCompatibleWith("text/html")
			.bodyText()
			.contains("Não encontramos esta página");
	}

	@Test
	void keepsThePagePrivate() {
		var response = open("").getResponse();

		assertThat(response.getHeader("Cache-Control")).contains("no-store");
		assertThat(response.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
		assertThat(response.getHeader("X-Robots-Tag")).contains("noindex");
		assertThat(response.getHeader("Set-Cookie")).isNull();
		assertThat(open("").getRequest().getSession(false)).isNull();
	}

	@Test
	void writesTheNameAsTextNotAsCode() {
		var other = Orders.number();
		orders.create(Orders.orderFrom(other, "<script>alert(1)</script>"));
		var link = new Messages(jdbc).of(other).getFirst().token();

		assertThat(mvc.get().uri("/c/" + link)).bodyText()
			.contains("&lt;script&gt;alert(1)&lt;/script&gt;")
			.doesNotContain("<script>alert");
	}

	private MvcTestResult open(String path) {
		return mvc.get().uri("/c/" + token + path).exchange();
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=ViewOrderTest`

Esperado: 9 falhas em 11 testes. `neverChangesTheOrderWhenOpened` e `keepsThePagePrivate` já passam, porque uma rota inexistente também não muda pedido nem cria cookie. Eles passam a valer quando a página existir.

- [ ] **Passo 3: criar a leitura do cliente**

`src/main/java/dev/naporta/order/CustomerOrder.java`:

````java
package dev.naporta.order;

import java.util.List;

public record CustomerOrder(String customerName, List<OrderItem> items, long totalCents, OrderStatus status,
		Address address) {

	public boolean canChange() {
		return address != null;
	}

}
````

Em `src/main/java/dev/naporta/order/OrderRepository.java`:

````diff
--- a/src/main/java/dev/naporta/order/OrderRepository.java
+++ b/src/main/java/dev/naporta/order/OrderRepository.java
@@ -11,6 +11,8 @@ interface OrderRepository extends JpaRepository<StoreOrder, Long> {
 
 	Optional<StoreOrder> findByNumber(String number);
 
+	Optional<StoreOrder> findByToken(String token);
+
 	@Lock(LockModeType.PESSIMISTIC_WRITE)
 	Optional<StoreOrder> findForChangeById(Long id);
 
````

Em `src/main/java/dev/naporta/order/OrderService.java`:

````diff
--- a/src/main/java/dev/naporta/order/OrderService.java
+++ b/src/main/java/dev/naporta/order/OrderService.java
@@ -60,6 +60,13 @@ public class OrderService {
 		return toView(orders.findByNumber(number).orElseThrow(OrderNotFoundException::new));
 	}
 
+	@Transactional(readOnly = true)
+	public CustomerOrder viewForCustomer(String token) {
+		var order = orders.findByToken(token).orElseThrow(OrderNotFoundException::new);
+		var address = Transitions.acceptsAddressCorrection(order.status()) ? order.address() : null;
+		return new CustomerOrder(order.customerName(), order.items(), order.totalCents(), order.status(), address);
+	}
+
 	@Transactional
 	public void confirmByCustomer(String token) {
 		change(byToken(token), OrderStatus.CONFIRMADO, null, Actor.CLIENTE, null);
````

O tratamento de erros da API passa a valer só para a API. Sem isso, um link errado responderia JSON ao cliente.

Em `src/main/java/dev/naporta/api/ApiErrors.java`:

````diff
--- a/src/main/java/dev/naporta/api/ApiErrors.java
+++ b/src/main/java/dev/naporta/api/ApiErrors.java
@@ -14,7 +14,7 @@ import dev.naporta.order.ContentConflictException;
 import dev.naporta.order.OrderNotFoundException;
 import dev.naporta.order.TransitionDeniedException;
 
-@RestControllerAdvice
+@RestControllerAdvice(basePackageClasses = ApiErrors.class)
 @Order(Ordered.HIGHEST_PRECEDENCE)
 class ApiErrors {
 
````

- [ ] **Passo 4: criar as páginas**

`src/main/java/dev/naporta/confirmation/ConfirmationController.java`:

````java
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
````

`src/main/resources/templates/confirmation/order.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head('Seu pedido')}"></head>
<body>
<main class="customer" th:with="total=${@format.money(order.totalCents)}">
	<small th:text="${store}"></small>
	<p class="notice" role="alert" th:if="${denied}">O pedido mudou antes desta ação, e ela não foi aplicada. Veja a situação atual.</p>
	<header th:switch="${order.status.name()}">
		<th:block th:case="CONFIRMADO">
			<div class="done"><svg th:replace="~{fragments :: icon('check')}"></svg></div>
			<h1>Pedido confirmado</h1>
			<p class="muted">A loja já pode enviar. Separe [[${total}]] para pagar na entrega.</p>
		</th:block>
		<th:block th:case="LIBERADO">
			<h1>Pedido liberado para envio</h1>
			<p class="muted">Separe [[${total}]] para pagar na entrega. Para mudar algo agora, fale com a loja.</p>
		</th:block>
		<th:block th:case="ENTREGUE">
			<h1>Pedido entregue</h1>
			<p class="muted">Obrigado pela compra.</p>
		</th:block>
		<th:block th:case="DEVOLVIDO">
			<h1>Pedido devolvido</h1>
			<p class="muted">O pacote voltou para a loja.</p>
		</th:block>
		<th:block th:case="CANCELADO">
			<h1>Pedido cancelado</h1>
			<p class="muted">Nada será enviado. Se mudou de ideia, fale com a loja.</p>
		</th:block>
		<th:block th:case="*">
			<h1>[[${order.customerName}]], confirma seu pedido?</h1>
			<p class="muted">Ele só sai para entrega depois da sua resposta.</p>
		</th:block>
	</header>
	<section class="card">
		<ul>
			<li th:each="item : ${order.items}">[[${item.quantity}]] × [[${item.description}]]</li>
		</ul>
		<p class="between total"><span>Pagar na entrega</span><span th:text="${total}"></span></p>
	</section>
	<section class="card" th:if="${order.canChange}" th:with="address=${order.address}">
		<div class="between">
			<h2>Entregar em</h2>
			<a class="link" th:href="@{/c/{token}/address(token=${token})}">Corrigir</a>
		</div>
		<p>
			[[${address.street}]], [[${address.streetNumber}]]<th:block th:if="${address.complement}">, [[${address.complement}]]</th:block><br>
			[[${address.district}]], [[${address.city}]], [[${address.state}]]<br>
			[[${address.postalCode}]]
		</p>
	</section>
	<div class="actions" th:if="${order.canChange}" th:with="confirmed=${order.status.name() == 'CONFIRMADO'}">
		<form method="post" th:unless="${confirmed}" th:action="@{/c/{token}/confirm(token=${token})}">
			<button class="button primary"><svg th:replace="~{fragments :: icon('check')}"></svg> Confirmar pedido</button>
		</form>
		<a class="button quiet" th:href="@{/c/{token}/cancel(token=${token})}" th:text="${confirmed} ? 'Cancelar pedido' : 'Não quero mais'"></a>
	</div>
</main>
</body>
</html>
````

`src/main/resources/templates/confirmation/cancel.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head('Cancelar pedido')}"></head>
<body>
<main class="customer">
	<small th:text="${store}"></small>
	<header>
		<h1>Cancelar o pedido?</h1>
		<p class="muted">Nada será enviado, e não dá para desfazer por aqui.</p>
	</header>
	<div class="actions">
		<form method="post" th:action="@{/c/{token}/cancel(token=${token})}">
			<button class="button primary">Sim, cancelar</button>
		</form>
		<a class="button quiet" th:href="@{/c/{token}(token=${token})}">Voltar ao pedido</a>
	</div>
</main>
</body>
</html>
````

`src/main/resources/templates/confirmation/address.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head('Corrigir endereço')}"></head>
<body>
<main class="customer">
	<small th:text="${store}"></small>
	<header>
		<h1>Corrigir endereço</h1>
		<p class="muted">A entrega continua em [[${order.address.city}]], [[${order.address.state}]]. Para outra cidade, fale com a loja.</p>
	</header>
	<form method="post" novalidate th:object="${form}" th:action="@{/c/{token}/address(token=${token})}">
		<div th:replace="~{:: field('postalCode', 'CEP', 'postal-code', 'numeric')}"></div>
		<div th:replace="~{:: field('street', 'Rua', 'address-line1', 'text')}"></div>
		<div class="pair">
			<div th:replace="~{:: field('streetNumber', 'Número', 'off', 'text')}"></div>
			<div th:replace="~{:: field('complement', 'Complemento', 'address-line2', 'text')}"></div>
		</div>
		<div th:replace="~{:: field('district', 'Bairro', 'address-level3', 'text')}"></div>
		<button class="button primary">Salvar endereço</button>
		<a class="button quiet" th:href="@{/c/{token}(token=${token})}">Voltar sem mudar</a>
	</form>
</main>
<th:block th:if="${false}">
	<div class="field" th:fragment="field(name, label, fill, keyboard)" th:with="wrong=${#fields.hasErrors(name)}">
		<label th:for="${name}" th:text="${label}"></label>
		<input th:field="*{__${name}__}" th:autocomplete="${fill}" th:inputmode="${keyboard}" th:attr="aria-invalid=${wrong}, aria-describedby=${wrong} ? ${name} + '-problem'">
		<p class="problem" th:if="${wrong}" th:id="${name} + '-problem'" th:text="${#fields.errors(name)[0]}"></p>
	</div>
</th:block>
</body>
</html>
````

- [ ] **Passo 5: rodar a suíte rápida e ver passar**

Esperado: 101 testes, nenhuma falha.

- [ ] **Passo 6: commit**

```bash
git add -A && git commit -m "Show the order to the customer without changing it"
```

---

### Tarefa 4: O cliente responde

**Arquivos:**
- Criar: `src/main/resources/messages.properties`
- Mudar: `confirmation/ConfirmationController.java`
- Teste: `confirmation/AnswerOrderTest.java`

- [ ] **Passo 1: escrever os testes**

`src/test/java/dev/naporta/confirmation/AnswerOrderTest.java`:

````java
package dev.naporta.confirmation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.naporta.IntegrationTest;
import dev.naporta.message.Messages;
import dev.naporta.order.Actor;
import dev.naporta.order.Address;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;

@ExtendWith(OutputCaptureExtension.class)
class AnswerOrderTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private OrderService orders;

	@Autowired
	private JdbcClient jdbc;

	private String number;

	private String token;

	@BeforeEach
	void createOrder() {
		number = Orders.number();
		orders.create(Orders.order(number));
		token = new Messages(jdbc).of(number).getFirst().token();
	}

	@Test
	void confirmsOnceEvenWithTwoClicks() {
		assertThat(send("/confirm")).hasRedirectedUrl("/c/" + token);
		assertThat(send("/confirm")).hasRedirectedUrl("/c/" + token);

		var order = orders.view(number);
		assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(order.history()).hasSize(2);
		assertThat(order.history().getLast().actor()).isEqualTo(Actor.CLIENTE);
	}

	@Test
	void cancels() {
		assertThat(send("/cancel")).hasRedirectedUrl("/c/" + token);

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CANCELADO);
	}

	@Test
	void correctsTheAddressAndKeepsWaitingForTheAnswer() {
		assertThat(send("/address", "street", " Rua das Palmeiras ", "streetNumber", "200", "complement", " ",
				"district", "Centro", "postalCode", "00000-001"))
			.hasRedirectedUrl("/c/" + token);

		var order = orders.view(number);
		assertThat(order.address()).isEqualTo(
				new Address("Rua das Palmeiras", "200", null, "Centro", "00000-001", "Cidade Exemplo", "SC"));
		assertThat(order.status()).isEqualTo(OrderStatus.AGUARDANDO);
	}

	@Test
	void explainsWhatIsWrongInTheAddressAndKeepsWhatWasTyped() {
		var before = orders.view(number);

		assertThat(send("/address", "street", "Rua das Palmeiras", "streetNumber", "", "district", "Centro",
				"postalCode", "123"))
			.hasStatus(400)
			.bodyText()
			.contains("Preencha este campo.", "Informe os 8 números do CEP.", "value=\"Rua das Palmeiras\"",
					"value=\"123\"", "aria-describedby=\"postalCode-problem\"");
		assertThat(orders.view(number)).isEqualTo(before);
	}

	@ParameterizedTest
	@ValueSource(strings = { "/confirm", "/cancel", "/address" })
	void tellsTheCustomerWhenTheOrderAlreadyLeft(String action) {
		orders.confirmByCustomer(token);
		orders.release(number);
		var before = orders.view(number);

		assertThat(send(action, "street", "Rua das Palmeiras", "streetNumber", "200", "district", "Centro",
				"postalCode", "00000-001"))
			.hasStatus(409)
			.bodyText()
			.contains("ela não foi aplicada", "Pedido liberado para envio")
			.doesNotContain("Rua das");
		assertThat(orders.view(number)).isEqualTo(before);
	}

	@Test
	void showsTheOrderWhenAnInvalidAddressArrivesTooLate() {
		orders.cancelByCustomer(token);

		assertThat(send("/address", "street", "")).hasRedirectedUrl("/c/" + token);
	}

	@Test
	void doesNotFindInventedLinks() {
		for (var action : List.of("/confirm", "/cancel")) {
			assertThat(mvc.post().uri("/c/codigo-inventado" + action)).hasStatus(404);
		}
	}

	@Test
	void logsNothingAboutTheCustomer(CapturedOutput output) {
		send("/address", "street", "Rua das Palmeiras", "streetNumber", "", "district", "Centro", "postalCode", "123");
		send("/confirm");
		orders.release(number);
		send("/cancel");

		assertThat(output).doesNotContain(token, "Maria", "00900000000", "Rua das");
	}

	private MvcTestResult send(String action, String... fields) {
		var request = mvc.post().uri("/c/" + token + action);
		for (var i = 0; i < fields.length; i += 2) {
			request = request.param(fields[i], fields[i + 1]);
		}
		return request.exchange();
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=AnswerOrderTest`

Esperado: os 10 testes falham, porque nenhuma rota recebe a resposta.

- [ ] **Passo 3: implementar**

Os avisos da API não mudam: ela usa o texto padrão de cada regra, e este arquivo só vale para os formulários.

`src/main/resources/messages.properties`:

````properties
NotBlank=Preencha este campo.
Size=Use um texto mais curto.
PlainText=Use só letras, números e pontuação.
Pattern.form.postalCode=Informe os 8 números do CEP.
````

Em `src/main/java/dev/naporta/confirmation/ConfirmationController.java`:

````diff
--- a/src/main/java/dev/naporta/confirmation/ConfirmationController.java
+++ b/src/main/java/dev/naporta/confirmation/ConfirmationController.java
@@ -1,12 +1,17 @@
 package dev.naporta.confirmation;
 
+import org.springframework.beans.propertyeditors.StringTrimmerEditor;
 import org.springframework.http.HttpStatus;
 import org.springframework.stereotype.Controller;
 import org.springframework.ui.Model;
+import org.springframework.validation.BindingResult;
+import org.springframework.web.bind.WebDataBinder;
 import org.springframework.web.bind.annotation.ExceptionHandler;
 import org.springframework.web.bind.annotation.GetMapping;
+import org.springframework.web.bind.annotation.InitBinder;
 import org.springframework.web.bind.annotation.ModelAttribute;
 import org.springframework.web.bind.annotation.PathVariable;
+import org.springframework.web.bind.annotation.PostMapping;
 import org.springframework.web.bind.annotation.RequestMapping;
 import org.springframework.web.bind.annotation.ResponseStatus;
 
@@ -14,6 +19,9 @@ import dev.naporta.StoreProperties;
 import dev.naporta.order.AddressCorrection;
 import dev.naporta.order.OrderNotFoundException;
 import dev.naporta.order.OrderService;
+import dev.naporta.order.TransitionDeniedException;
+import jakarta.servlet.http.HttpServletResponse;
+import jakarta.validation.Valid;
 
 @Controller
 @RequestMapping("/c/{token}")
@@ -30,6 +38,11 @@ class ConfirmationController {
 		this.store = store;
 	}
 
+	@InitBinder("form")
+	void trim(WebDataBinder binder) {
+		binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
+	}
+
 	@ModelAttribute("store")
 	String store() {
 		return store.name();
@@ -59,6 +72,43 @@ class ConfirmationController {
 		return "confirmation/address";
 	}
 
+	@PostMapping("/confirm")
+	String confirm(@PathVariable String token, Model model, HttpServletResponse response) {
+		return change(() -> orders.confirmByCustomer(token), token, model, response);
+	}
+
+	@PostMapping("/cancel")
+	String cancel(@PathVariable String token, Model model, HttpServletResponse response) {
+		return change(() -> orders.cancelByCustomer(token), token, model, response);
+	}
+
+	@PostMapping("/address")
+	String correctAddress(@PathVariable String token, @Valid @ModelAttribute("form") AddressCorrection form,
+			BindingResult problems, Model model, HttpServletResponse response) {
+		if (!problems.hasErrors()) {
+			return change(() -> orders.correctAddress(token, form), token, model, response);
+		}
+		var order = orders.viewForCustomer(token);
+		if (!order.canChange()) {
+			return BACK_TO_ORDER;
+		}
+		response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
+		model.addAttribute("order", order);
+		return "confirmation/address";
+	}
+
+	private String change(Runnable action, String token, Model model, HttpServletResponse response) {
+		try {
+			action.run();
+			return BACK_TO_ORDER;
+		}
+		catch (TransitionDeniedException denied) {
+			response.setStatus(HttpServletResponse.SC_CONFLICT);
+			model.addAttribute("denied", true);
+			return view(token, model);
+		}
+	}
+
 	@ExceptionHandler(OrderNotFoundException.class)
 	@ResponseStatus(HttpStatus.NOT_FOUND)
 	String notFound(Model model) {
````

- [ ] **Passo 4: rodar a suíte rápida e ver passar**

Esperado: 111 testes, nenhuma falha.

- [ ] **Passo 5: commit**

```bash
git add -A && git commit -m "Let the customer confirm, cancel or correct the address"
```

---

### Tarefa 5: Listas e números do painel

**Arquivos:**
- Criar: `panel/OrderList.java`, `panel/PanelQueries.java`, `panel/PanelController.java`, `templates/panel/sidebar.html`, `templates/panel/orders.html`
- Mudar: `messages.properties`
- Teste: `panel/PanelNumbersTest.java`, `panel/OrderListsTest.java`

- [ ] **Passo 1: escrever os testes**

O primeiro teste usa 13 pedidos com o resultado calculado à mão: 5 entregues e 3 devolvidos, dos quais 2 por recusa. O frete perdido soma os 3 devolvidos. O evitado soma só os 2 que o cliente cancelou, e não o que a loja cancelou.

`src/test/java/dev/naporta/panel/PanelNumbersTest.java`:

````java
package dev.naporta.panel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.naporta.IntegrationTest;
import dev.naporta.message.Messages;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;
import dev.naporta.order.ReturnReason;
import dev.naporta.panel.PanelQueries.Numbers;

class PanelNumbersTest extends IntegrationTest {

	private static final long FREIGHT = 2350 + 2350;

	@Autowired
	private PanelQueries queries;

	@Autowired
	private OrderService orders;

	@Autowired
	private JdbcClient jdbc;

	private Messages messages;

	@BeforeEach
	void clear() {
		messages = new Messages(jdbc);
		messages.clear();
	}

	@Test
	void startsWithNothing() {
		assertThat(queries.numbers()).isEqualTo(new Numbers(0, 0, 0, 0, 0));
	}

	@Test
	void countsOnlyWhatEachNumberPromises() {
		for (var i = 0; i < 5; i++) {
			finish(OrderStatus.ENTREGUE, null);
		}
		finish(OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		finish(OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		finish(OrderStatus.DEVOLVIDO, ReturnReason.AUSENCIA);
		orders.cancelByCustomer(token(create()));
		var confirmed = create();
		orders.confirmByCustomer(token(confirmed));
		orders.cancelByCustomer(token(confirmed));
		orders.cancelByShop(create(), "Sem estoque");
		release();
		create();

		assertThat(queries.numbers()).isEqualTo(new Numbers(8, 3, 2, 3 * FREIGHT, 2 * FREIGHT));
	}

	private void finish(OrderStatus result, ReturnReason reason) {
		orders.recordResult(release(), result, reason);
	}

	private String release() {
		var number = create();
		orders.confirmByShop(number, "Confirmou por telefone");
		orders.release(number);
		return number;
	}

	private String create() {
		var number = Orders.number();
		orders.create(Orders.order(number));
		return number;
	}

	private String token(String number) {
		return messages.of(number).getFirst().token();
	}

}
````

`src/test/java/dev/naporta/panel/OrderListsTest.java`:

````java
package dev.naporta.panel;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.naporta.IntegrationTest;
import dev.naporta.TestClock;
import dev.naporta.deadline.DeadlineJob;
import dev.naporta.message.MessageSender;
import dev.naporta.message.Messages;
import dev.naporta.message.RecordingChannel;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;
import dev.naporta.order.ReturnReason;

@WithMockUser
class OrderListsTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private OrderService orders;

	@Autowired
	private MessageSender sender;

	@Autowired
	private DeadlineJob deadlines;

	@Autowired
	private RecordingChannel channel;

	@Autowired
	private TestClock clock;

	@Autowired
	private JdbcClient jdbc;

	@BeforeEach
	void clear() {
		new Messages(jdbc).clear();
		channel.reset();
	}

	@Test
	void opensWithTheOrdersThatNeedADecision() {
		var late = create();
		sender.sendDue();
		clock.advance(Duration.ofHours(24));
		deadlines.apply();
		clock.advance(Duration.ofHours(2));
		var waiting = create();

		assertThat(open("")).hasStatusOk()
			.bodyText()
			.contains(late, "Maria", "Luminária de mesa", "R$ 159,90", "Prazo de resposta vencido", "há 2 h")
			.doesNotContain(waiting);
		assertThat(count("sem-resposta")).isEqualTo(1);
		assertThat(count("aguardando")).isEqualTo(1);
		assertThat(count("encerrados")).isZero();
	}

	@Test
	void separatesOrdersBySituation() {
		var waiting = create();
		var confirmed = create();
		orders.confirmByShop(confirmed, "Confirmou por telefone");
		var released = release();
		var returned = release();
		orders.recordResult(returned, OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		var canceled = create();
		orders.cancelByShop(canceled, "Sem estoque");

		assertThat(open("?list=aguardando")).bodyText().contains(waiting).doesNotContain(confirmed, released);
		assertThat(open("?list=confirmados")).bodyText().contains(confirmed).doesNotContain(waiting, released);
		assertThat(open("?list=liberados")).bodyText().contains(released).doesNotContain(confirmed, returned);
		assertThat(open("?list=encerrados")).bodyText()
			.contains(returned, "Devolvido: recusa", canceled, "Cancelado")
			.doesNotContain(released);
		assertThat(count("encerrados")).isEqualTo(2);
	}

	@Test
	void showsTheNumbersAndSaysWhenThereAreNone() {
		assertThat(open("")).bodyText().contains("Nenhum pedido aqui.", "sem dados", "R$ 0,00");

		orders.recordResult(release(), OrderStatus.DEVOLVIDO, ReturnReason.RECUSA);
		orders.recordResult(release(), OrderStatus.ENTREGUE, null);
		orders.recordResult(release(), OrderStatus.ENTREGUE, null);

		assertThat(open("")).bodyText().contains("33,3%", "1 de 3 pedidos", "R$ 47,00");
	}

	@Test
	void splitsLongListsInPages() {
		for (var i = 0; i < PanelQueries.PAGE_SIZE + 1; i++) {
			create();
		}

		assertThat(rows("?list=aguardando")).isEqualTo(PanelQueries.PAGE_SIZE);
		assertThat(open("?list=aguardando")).bodyText().contains("Mais antigos").doesNotContain("Mais recentes");
		assertThat(rows("?list=aguardando&page=1")).isEqualTo(1);
		assertThat(open("?list=aguardando&page=1")).bodyText().contains("Mais recentes").doesNotContain("Mais antigos");
		assertThat(rows("?list=aguardando&page=-1")).isEqualTo(PanelQueries.PAGE_SIZE);
	}

	@Test
	void givesEachConnectionBackToTheDatabasePool() {
		create();

		for (var visit = 0; visit < 20; visit++) {
			assertThat(open("")).hasStatusOk();
		}
	}

	@Test
	void fallsBackToTheFirstListWhenTheNameIsUnknown() {
		assertThat(open("?list=inventada")).hasStatusOk().bodyText().contains("<h1>Sem resposta</h1>");
	}

	private long count(String list) {
		var item = Pattern.compile("list=" + list + "\".*?<b>(\\d+)</b>", Pattern.DOTALL).matcher(body(""));
		assertThat(item.find()).isTrue();
		return Long.parseLong(item.group(1));
	}

	private long rows(String query) {
		return Pattern.compile("href=\"/panel/orders/").matcher(body(query)).results().count();
	}

	private String body(String query) {
		return new String(open(query).getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
	}

	private MvcTestResult open(String query) {
		return mvc.get().uri("/panel/orders" + query).exchange();
	}

	private String release() {
		var number = create();
		orders.confirmByShop(number, "Confirmou por telefone");
		orders.release(number);
		return number;
	}

	private String create() {
		var number = Orders.number();
		orders.create(Orders.order(number));
		return number;
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest='PanelNumbersTest,OrderListsTest'`

Esperado: erro de compilação, porque `PanelQueries` não existe.

- [ ] **Passo 3: criar as consultas**

Atenção em `countByStatus`: o `.list()` antes do `.stream()` é obrigatório. No protótipo, a primeira versão usava `.stream()` direto, cada página aberta prendia uma conexão com o banco, e o painel parava depois de dez visitas. O teste `givesEachConnectionBackToTheDatabasePool` guarda essa correção.

`src/main/java/dev/naporta/panel/OrderList.java`:

````java
package dev.naporta.panel;

import java.util.Arrays;
import java.util.Set;

import dev.naporta.order.OrderStatus;

enum OrderList {

	UNANSWERED("sem-resposta", "Sem resposta", "circle-question-mark", OrderStatus.SEM_RESPOSTA),
	WAITING("aguardando", "Aguardando", "clock", OrderStatus.AGUARDANDO),
	CONFIRMED("confirmados", "Confirmados", "check", OrderStatus.CONFIRMADO),
	RELEASED("liberados", "Liberados", "truck", OrderStatus.LIBERADO),
	CLOSED("encerrados", "Encerrados", "archive", OrderStatus.ENTREGUE, OrderStatus.DEVOLVIDO, OrderStatus.CANCELADO);

	final String slug;

	final String title;

	final String icon;

	final Set<OrderStatus> statuses;

	OrderList(String slug, String title, String icon, OrderStatus... statuses) {
		this.slug = slug;
		this.title = title;
		this.icon = icon;
		this.statuses = Set.of(statuses);
	}

	static OrderList named(String slug) {
		return Arrays.stream(values()).filter(list -> list.slug.equals(slug)).findFirst().orElse(UNANSWERED);
	}

	static OrderList containing(OrderStatus status) {
		return Arrays.stream(values()).filter(list -> list.statuses.contains(status)).findFirst().orElseThrow();
	}

}
````

`src/main/java/dev/naporta/panel/PanelQueries.java`:

````java
package dev.naporta.panel;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import dev.naporta.order.OrderStatus;
import dev.naporta.order.ReturnReason;

@Component
class PanelQueries {

	static final int PAGE_SIZE = 50;

	record Row(String number, String customerName, String firstItem, int items, long totalCents, OrderStatus status,
			ReturnReason returnReason, String detail, Instant statusSince) {

	}

	record Page(List<Row> rows, int number, boolean hasMore) {

	}

	record Numbers(long finished, long returned, long refused, long lostFreightCents, long avoidedFreightCents) {

	}

	private record StatusCount(OrderStatus status, long total) {

	}

	private final JdbcClient jdbc;

	PanelQueries(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Map<OrderStatus, Long> countByStatus() {
		return jdbc.sql("select status, count(*) as total from orders group by status")
			.query(StatusCount.class)
			.list()
			.stream()
			.collect(Collectors.toMap(StatusCount::status, StatusCount::total));
	}

	Page page(OrderList list, int number) {
		var rows = jdbc.sql("""
				select o.number, o.customer_name, o.total_cents, o.status, o.return_reason, o.status_since,
					(select i.description from order_items i where i.order_id = o.id and i.line = 0) as first_item,
					(select count(*) from order_items i where i.order_id = o.id) as items,
					(select h.detail from order_history h
						where h.order_id = o.id and h.to_status = o.status and h.from_status <> h.to_status
						order by h.id desc limit 1) as detail
				from orders o
				where o.status in (:statuses)
				order by o.status_since desc, o.id desc
				limit :limit offset :offset""")
			.param("statuses", list.statuses.stream().map(Enum::name).toList())
			.param("limit", PAGE_SIZE + 1)
			.param("offset", (long) number * PAGE_SIZE)
			.query(Row.class)
			.list();
		return new Page(rows.stream().limit(PAGE_SIZE).toList(), number, rows.size() > PAGE_SIZE);
	}

	Numbers numbers() {
		return jdbc.sql("""
				select
					count(*) filter (where o.status in ('ENTREGUE', 'DEVOLVIDO')) as finished,
					count(*) filter (where o.status = 'DEVOLVIDO') as returned,
					count(*) filter (where o.return_reason = 'RECUSA') as refused,
					coalesce(sum(o.freight_out_cents + o.freight_return_cents)
						filter (where o.status = 'DEVOLVIDO'), 0) as lost_freight_cents,
					coalesce(sum(o.freight_out_cents + o.freight_return_cents)
						filter (where exists (select 1 from order_history h
							where h.order_id = o.id and h.to_status = 'CANCELADO' and h.actor = 'CLIENTE')), 0)
						as avoided_freight_cents
				from orders o""").query(Numbers.class).single();
	}

}
````

- [ ] **Passo 4: criar as páginas**

`src/main/java/dev/naporta/panel/PanelController.java`:

````java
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
````

Em `src/main/resources/messages.properties`:

````diff
--- a/src/main/resources/messages.properties
+++ b/src/main/resources/messages.properties
@@ -2,3 +2,15 @@ NotBlank=Preencha este campo.
 Size=Use um texto mais curto.
 PlainText=Use só letras, números e pontuação.
 Pattern.form.postalCode=Informe os 8 números do CEP.
+
+status.AGUARDANDO=Aguardando
+status.SEM_RESPOSTA=Sem resposta
+status.CONFIRMADO=Confirmado
+status.LIBERADO=Liberado
+status.ENTREGUE=Entregue
+status.DEVOLVIDO=Devolvido
+status.CANCELADO=Cancelado
+
+reason.RECUSA=recusa
+reason.AUSENCIA=ausência
+reason.ENDERECO=endereço errado
````

`src/main/resources/templates/panel/sidebar.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<body>
<header class="sidebar" th:fragment="sidebar">
	<div class="brand"><svg th:replace="~{fragments :: icon('package-check')}"></svg> Na Porta</div>
	<nav aria-label="Pedidos">
		<small>Pedidos</small>
		<a class="item" th:each="item : ${menu}" th:classappend="${item.attention} ? 'attention'" th:href="@{/panel/orders(list=${item.slug})}" th:aria-current="${item.current} ? 'page'">
			<svg th:replace="~{fragments :: icon(${item.icon})}"></svg> [[${item.title}]] <b th:text="${item.total}"></b>
		</a>
	</nav>
	<div class="foot">
		<button class="item" type="button" data-toggle-theme hidden><svg th:replace="~{fragments :: icon('sun-moon')}"></svg> Aparência</button>
		<form method="post" th:action="@{/panel/logout}">
			<button class="item"><svg th:replace="~{fragments :: icon('log-out')}"></svg> Sair</button>
		</form>
	</div>
</header>
</body>
</html>
````

`src/main/resources/templates/panel/orders.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head(${title} + ' · Na Porta')}"></head>
<body class="shell">
<div th:replace="~{panel/sidebar :: sidebar}"></div>
<main class="content">
	<h1 th:text="${title}"></h1>
	<dl class="card numbers" th:with="finished=${numbers.finished}">
		<div>
			<dt>Taxa de recusa</dt>
			<dd th:text="${@format.percent(numbers.refused, finished)}"></dd>
			<dd>[[${numbers.refused}]] de [[${finished}]] pedidos</dd>
		</div>
		<div>
			<dt>Taxa de devolução</dt>
			<dd th:text="${@format.percent(numbers.returned, finished)}"></dd>
			<dd>[[${numbers.returned}]] de [[${finished}]] pedidos</dd>
		</div>
		<div>
			<dt>Frete perdido</dt>
			<dd th:text="${@format.money(numbers.lostFreightCents)}"></dd>
			<dd>ida e volta das devoluções</dd>
		</div>
		<div>
			<dt>Frete evitado</dt>
			<dd th:text="${@format.money(numbers.avoidedFreightCents)}"></dd>
			<dd>estimativa, cancelados a tempo</dd>
		</div>
	</dl>
	<div class="card table">
		<p class="empty" th:if="${page.rows.isEmpty()}">Nenhum pedido aqui.</p>
		<table th:unless="${page.rows.isEmpty()}">
			<thead>
				<tr><th>Pedido</th><th>Cliente</th><th>Situação</th><th class="end">Valor</th><th class="end">Desde</th></tr>
			</thead>
			<tbody>
				<tr th:each="row : ${page.rows}">
					<td><a th:href="@{/panel/orders/{number}(number=${row.number})}" th:text="${row.number}"></a></td>
					<td>[[${row.customerName}]]<small>[[${row.firstItem}]]<th:block th:if="${row.items > 1}"> e mais [[${row.items - 1}]]</th:block></small></td>
					<td th:switch="${row.status.name()}">
						<span class="pill attention" th:case="SEM_RESPOSTA" th:text="${row.detail}"></span>
						<span class="pill" th:case="DEVOLVIDO">[[#{status.DEVOLVIDO}]]: [[#{${'reason.' + row.returnReason}}]]</span>
						<span class="pill" th:case="*" th:text="#{${'status.' + row.status}}"></span>
					</td>
					<td class="end" th:text="${@format.money(row.totalCents)}"></td>
					<td class="end"><time class="muted" th:datetime="${row.statusSince}" th:title="${@format.moment(row.statusSince)}" th:text="${@format.since(row.statusSince)}"></time></td>
				</tr>
			</tbody>
		</table>
	</div>
	<nav class="pages" aria-label="Páginas" th:if="${page.number > 0 or page.hasMore}">
		<span><a th:if="${page.number > 0}" th:href="@{/panel/orders(list=${slug},page=${page.number - 1})}">Mais recentes</a></span>
		<span><a th:if="${page.hasMore}" th:href="@{/panel/orders(list=${slug},page=${page.number + 1})}">Mais antigos</a></span>
	</nav>
</main>
</body>
</html>
````

- [ ] **Passo 5: rodar a suíte rápida e ver passar**

Esperado: 119 testes, nenhuma falha.

- [ ] **Passo 6: commit**

```bash
git add -A && git commit -m "Show the shop its orders by situation and what refusals cost"
```

---

### Tarefa 6: Pedido aberto e decisão da loja

**Arquivos:**
- Criar: `panel/DecisionForm.java`, `panel/Timeline.java`, `templates/panel/order.html`
- Mudar: `order/Transitions.java`, `panel/PanelQueries.java`, `panel/PanelController.java`, `messages.properties`
- Teste: `panel/OrderPageTest.java`

- [ ] **Passo 1: escrever os testes**

`src/test/java/dev/naporta/panel/OrderPageTest.java`:

````java
package dev.naporta.panel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.naporta.IntegrationTest;
import dev.naporta.TestClock;
import dev.naporta.deadline.DeadlineJob;
import dev.naporta.message.MessageSender;
import dev.naporta.message.Messages;
import dev.naporta.message.RecordingChannel;
import dev.naporta.order.Actor;
import dev.naporta.order.OrderService;
import dev.naporta.order.OrderStatus;
import dev.naporta.order.Orders;

@WithMockUser
class OrderPageTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private OrderService orders;

	@Autowired
	private MessageSender sender;

	@Autowired
	private DeadlineJob deadlines;

	@Autowired
	private RecordingChannel channel;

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
	void showsTheOrderAndEverythingThatHappened() {
		clock.advance(Duration.ofMinutes(1));
		sender.sendDue();
		clock.advance(Duration.ofMinutes(1));
		orders.correctAddress(token(), Orders.correction());
		clock.advance(Duration.ofHours(4));
		deadlines.apply();
		sender.sendDue();
		clock.advance(Duration.ofHours(20));
		deadlines.apply();

		assertThat(open()).hasStatusOk()
			.bodyText()
			.contains("Pedido " + number, "Maria, (00) 90000-0000", "1 × Luminária de mesa", "R$ 159,90",
					"Rua das Palmeiras, 200", "R$ 23,50 ida e R$ 23,50 volta")
			.containsSubsequence("Pedido recebido", "Confirmação enviada", "Endereço corrigido", "Lembrete enviado",
					"Prazo de resposta vencido");
	}

	@Test
	void confirmsWithTheReasonInTheHistory() {
		assertThat(decide("CONFIRMAR", "Confirmou por <b>telefone</b>")).hasRedirectedUrl("/panel/orders/" + number);

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CONFIRMADO);
		assertThat(orders.view(number).history().getLast().actor()).isEqualTo(Actor.LOJA);
		assertThat(open()).bodyText().contains("Confirmou por &lt;b&gt;telefone&lt;/b&gt;");
	}

	@Test
	void cancels() {
		assertThat(decide("CANCELAR", "Sem estoque")).hasRedirectedUrl("/panel/orders/" + number);

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CANCELADO);
	}

	@Test
	void asksForTheReason() {
		assertThat(decide("CANCELAR", "  ")).hasStatus(400).bodyText().contains("Preencha este campo.");

		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.AGUARDANDO);
	}

	@Test
	void offersOnlyWhatTheOrderAccepts() {
		assertThat(open()).bodyText().contains("value=\"CONFIRMAR\"", "value=\"CANCELAR\"");

		orders.confirmByCustomer(token());
		assertThat(open()).bodyText().contains("value=\"CANCELAR\"").doesNotContain("value=\"CONFIRMAR\"");

		orders.release(number);
		assertThat(open()).bodyText().doesNotContain("value=\"CANCELAR\"", "value=\"CONFIRMAR\"");
	}

	@Test
	void doesNotOverrideTheCustomerWhoAnsweredFirst() {
		orders.cancelByCustomer(token());

		var answer = decide("CONFIRMAR", "Confirmou por telefone");

		assertThat(answer).hasRedirectedUrl("/panel/orders/" + number);
		assertThat(answer).flash().containsEntry("denied", true);
		assertThat(orders.view(number).status()).isEqualTo(OrderStatus.CANCELADO);
		assertThat(mvc.get().uri("/panel/orders/" + number).flashAttr("denied", true)).bodyText()
			.contains("O pedido mudou antes da sua decisão");
	}

	@Test
	void answersInHtmlWhenTheOrderDoesNotExist() {
		assertThat(mvc.get().uri("/panel/orders/inventado")).hasStatus(404)
			.bodyText()
			.contains("Não encontramos esta página");
	}

	private MvcTestResult open() {
		return mvc.get().uri("/panel/orders/" + number).exchange();
	}

	private MvcTestResult decide(String decision, String reason) {
		return mvc.post()
			.uri("/panel/orders/" + number + "/decision")
			.param("decision", decision)
			.param("reason", reason)
			.with(csrf())
			.exchange();
	}

	private String token() {
		return messages.of(number).getFirst().token();
	}

}
````

- [ ] **Passo 2: rodar e ver falhar**

Rodar: `./mvnw -q test -Dtest=OrderPageTest`

Esperado: os 7 testes falham, porque a página do pedido não existe.

- [ ] **Passo 3: abrir a tabela de mudanças para o painel e juntar o histórico**

Em `src/main/java/dev/naporta/order/Transitions.java`:

````diff
--- a/src/main/java/dev/naporta/order/Transitions.java
+++ b/src/main/java/dev/naporta/order/Transitions.java
@@ -14,7 +14,7 @@ import static dev.naporta.order.OrderStatus.SEM_RESPOSTA;
 import java.util.Map;
 import java.util.Set;
 
-final class Transitions {
+public final class Transitions {
 
 	private static final Map<OrderStatus, Map<OrderStatus, Set<Actor>>> ALLOWED = Map.of(
 			AGUARDANDO, Map.of(
@@ -36,7 +36,7 @@ final class Transitions {
 	private Transitions() {
 	}
 
-	static boolean allowed(OrderStatus from, OrderStatus to, Actor actor) {
+	public static boolean allowed(OrderStatus from, OrderStatus to, Actor actor) {
 		return ALLOWED.getOrDefault(from, Map.of()).getOrDefault(to, Set.of()).contains(actor);
 	}
 
````

Em `src/main/java/dev/naporta/panel/PanelQueries.java`:

````diff
--- a/src/main/java/dev/naporta/panel/PanelQueries.java
+++ b/src/main/java/dev/naporta/panel/PanelQueries.java
@@ -29,6 +29,10 @@ class PanelQueries {
 
 	}
 
+	record SentMessage(String type, Instant sentAt) {
+
+	}
+
 	private record StatusCount(OrderStatus status, long total) {
 
 	}
@@ -67,6 +71,13 @@ class PanelQueries {
 		return new Page(rows.stream().limit(PAGE_SIZE).toList(), number, rows.size() > PAGE_SIZE);
 	}
 
+	List<SentMessage> sentMessages(String number) {
+		return jdbc.sql("""
+				select m.type, m.sent_at from messages m join orders o on o.id = m.order_id
+				where o.number = :number and m.status = 'ENVIADA'
+				order by m.sent_at""").param("number", number).query(SentMessage.class).list();
+	}
+
 	Numbers numbers() {
 		return jdbc.sql("""
 				select
````

`src/main/java/dev/naporta/panel/Timeline.java`:

````java
package dev.naporta.panel;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import dev.naporta.order.OrderView;
import dev.naporta.panel.PanelQueries.SentMessage;

record Timeline(List<Entry> entries) {

	record Entry(Instant at, String title, String author, String detail) {

	}

	static Timeline of(OrderView order, List<SentMessage> messages) {
		var changes = order.history().stream().map(Timeline::entry);
		var sent = messages.stream()
			.map(message -> new Entry(message.sentAt(), "message." + message.type(), "author.MENSAGEM", null));
		return new Timeline(Stream.concat(changes, sent).sorted(Comparator.comparing(Entry::at)).toList());
	}

	private static Entry entry(OrderView.Change change) {
		var author = "author." + change.actor();
		if (change.from() == change.to()) {
			return new Entry(change.at(), "history.ENDERECO", author, null);
		}
		return new Entry(change.at(), "history." + change.to(), author, change.detail());
	}

}
````

- [ ] **Passo 4: criar a página e a decisão**

`src/main/java/dev/naporta/panel/DecisionForm.java`:

````java
package dev.naporta.panel;

import dev.naporta.order.PlainText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record DecisionForm(@NotNull Decision decision, @NotBlank @Size(max = 200) @PlainText String reason) {

	enum Decision {

		CONFIRMAR, CANCELAR

	}

}
````

Em `src/main/java/dev/naporta/panel/PanelController.java`:

````diff
--- a/src/main/java/dev/naporta/panel/PanelController.java
+++ b/src/main/java/dev/naporta/panel/PanelController.java
@@ -3,11 +3,31 @@ package dev.naporta.panel;
 import java.util.Arrays;
 import java.util.List;
 
+import org.springframework.beans.propertyeditors.StringTrimmerEditor;
+import org.springframework.http.HttpStatus;
 import org.springframework.stereotype.Controller;
 import org.springframework.ui.Model;
+import org.springframework.validation.BindingResult;
+import org.springframework.web.bind.WebDataBinder;
+import org.springframework.web.bind.annotation.ExceptionHandler;
 import org.springframework.web.bind.annotation.GetMapping;
+import org.springframework.web.bind.annotation.InitBinder;
+import org.springframework.web.bind.annotation.ModelAttribute;
+import org.springframework.web.bind.annotation.PathVariable;
+import org.springframework.web.bind.annotation.PostMapping;
 import org.springframework.web.bind.annotation.RequestMapping;
 import org.springframework.web.bind.annotation.RequestParam;
+import org.springframework.web.bind.annotation.ResponseStatus;
+import org.springframework.web.servlet.mvc.support.RedirectAttributes;
+
+import dev.naporta.order.Actor;
+import dev.naporta.order.OrderNotFoundException;
+import dev.naporta.order.OrderService;
+import dev.naporta.order.OrderStatus;
+import dev.naporta.order.TransitionDeniedException;
+import dev.naporta.order.Transitions;
+import jakarta.servlet.http.HttpServletResponse;
+import jakarta.validation.Valid;
 
 @Controller
 @RequestMapping("/panel/orders")
@@ -19,8 +39,16 @@ class PanelController {
 
 	private final PanelQueries queries;
 
-	PanelController(PanelQueries queries) {
+	private final OrderService orders;
+
+	PanelController(PanelQueries queries, OrderService orders) {
 		this.queries = queries;
+		this.orders = orders;
+	}
+
+	@InitBinder("form")
+	void trim(WebDataBinder binder) {
+		binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
 	}
 
 	@GetMapping
@@ -35,6 +63,48 @@ class PanelController {
 		return "panel/orders";
 	}
 
+	@GetMapping("/{number}")
+	String view(@PathVariable String number, Model model) {
+		model.addAttribute("form", new DecisionForm(null, null));
+		return show(number, model);
+	}
+
+	@PostMapping("/{number}/decision")
+	String decide(@PathVariable String number, @Valid @ModelAttribute("form") DecisionForm form,
+			BindingResult problems, Model model, RedirectAttributes redirect, HttpServletResponse response) {
+		if (problems.hasErrors()) {
+			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
+			return show(number, model);
+		}
+		try {
+			switch (form.decision()) {
+				case CONFIRMAR -> orders.confirmByShop(number, form.reason());
+				case CANCELAR -> orders.cancelByShop(number, form.reason());
+			}
+		}
+		catch (TransitionDeniedException denied) {
+			redirect.addFlashAttribute("denied", true);
+		}
+		return "redirect:/panel/orders/{number}";
+	}
+
+	@ExceptionHandler(OrderNotFoundException.class)
+	@ResponseStatus(HttpStatus.NOT_FOUND)
+	String notFound(Model model) {
+		model.addAttribute("status", 404);
+		return "error";
+	}
+
+	private String show(String number, Model model) {
+		var order = orders.view(number);
+		model.addAttribute("menu", menu(OrderList.containing(order.status())));
+		model.addAttribute("order", order);
+		model.addAttribute("timeline", Timeline.of(order, queries.sentMessages(number)).entries());
+		model.addAttribute("canConfirm", Transitions.allowed(order.status(), OrderStatus.CONFIRMADO, Actor.LOJA));
+		model.addAttribute("canCancel", Transitions.allowed(order.status(), OrderStatus.CANCELADO, Actor.LOJA));
+		return "panel/order";
+	}
+
 	private List<MenuItem> menu(OrderList current) {
 		var totals = queries.countByStatus();
 		return Arrays.stream(OrderList.values()).map(list -> {
````

Em `src/main/resources/messages.properties`:

````diff
--- a/src/main/resources/messages.properties
+++ b/src/main/resources/messages.properties
@@ -14,3 +14,19 @@ status.CANCELADO=Cancelado
 reason.RECUSA=recusa
 reason.AUSENCIA=ausência
 reason.ENDERECO=endereço errado
+
+history.AGUARDANDO=Pedido recebido
+history.SEM_RESPOSTA=Sem resposta
+history.CONFIRMADO=Pedido confirmado
+history.LIBERADO=Liberado para envio
+history.ENTREGUE=Entregue
+history.DEVOLVIDO=Devolvido
+history.CANCELADO=Pedido cancelado
+history.ENDERECO=Endereço corrigido
+message.CONFIRMACAO=Confirmação enviada
+message.LEMBRETE=Lembrete enviado
+
+author.CLIENTE=pelo cliente
+author.LOJA=pela loja
+author.RELOGIO=pelo sistema
+author.MENSAGEM=mensagem ao cliente
````

`src/main/resources/templates/panel/order.html`:

````html
<!doctype html>
<html lang="pt-BR" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments :: head('Pedido ' + ${order.number} + ' · Na Porta')}"></head>
<body class="shell">
<div th:replace="~{panel/sidebar :: sidebar}"></div>
<main class="content" th:with="address=${order.address}">
	<div class="heading">
		<h1>Pedido [[${order.number}]]</h1>
		<span class="pill" th:classappend="${order.status.name() == 'SEM_RESPOSTA'} ? 'attention'" th:text="#{${'status.' + order.status}}"></span>
	</div>
	<p class="notice" role="alert" th:if="${denied}">O pedido mudou antes da sua decisão, e ela não foi aplicada. Veja a situação atual.</p>
	<div class="columns">
		<div class="stack">
			<section class="card">
				<h2>Entrega</h2>
				<dl class="facts">
					<dt>Cliente</dt>
					<dd>[[${order.customerName}]], [[${@format.phone(order.customerPhone)}]]</dd>
					<dt>Itens</dt>
					<dd><div th:each="item : ${order.items}">[[${item.quantity}]] × [[${item.description}]]</div></dd>
					<dt>Valor</dt>
					<dd>[[${@format.money(order.totalCents)}]], a pagar na entrega</dd>
					<dt>Endereço</dt>
					<dd>
						[[${address.street}]], [[${address.streetNumber}]]<th:block th:if="${address.complement}">, [[${address.complement}]]</th:block>, [[${address.district}]]<br>
						[[${address.city}]], [[${address.state}]], <span class="nowrap">[[${address.postalCode}]]</span>
					</dd>
					<dt>Frete</dt>
					<dd>[[${@format.money(order.freightOutCents)}]] ida e [[${@format.money(order.freightReturnCents)}]] volta</dd>
					<th:block th:if="${order.returnReason}">
						<dt>Devolução</dt>
						<dd th:text="#{${'reason.' + order.returnReason}}"></dd>
					</th:block>
				</dl>
			</section>
			<section class="card">
				<h2>Histórico</h2>
				<ol class="timeline">
					<li th:each="entry : ${timeline}">
						<div>[[#{${entry.title}}]]<small>[[#{${entry.author}}]]<th:block th:if="${entry.detail}">: [[${entry.detail}]]</th:block></small></div>
						<time class="muted" th:datetime="${entry.at}" th:text="${@format.moment(entry.at)}"></time>
					</li>
				</ol>
			</section>
		</div>
		<section class="card stack" th:if="${canCancel}">
			<form method="post" novalidate th:object="${form}" th:action="@{/panel/orders/{number}/decision(number=${order.number})}" th:with="wrong=${#fields.hasErrors('reason')}">
				<h2>Sua decisão</h2>
				<p class="muted"><small>Fale com o cliente antes. O motivo fica no histórico.</small></p>
				<div class="field">
					<label for="reason">Motivo</label>
					<textarea th:field="*{reason}" rows="3" maxlength="200" th:attr="aria-invalid=${wrong}, aria-describedby=${wrong} ? 'reason-problem'"></textarea>
					<p class="problem" id="reason-problem" th:if="${wrong}" th:text="${#fields.errors('reason')[0]}"></p>
				</div>
				<button class="button primary" name="decision" value="CONFIRMAR" th:if="${canConfirm}">Confirmar pedido</button>
				<button class="button" name="decision" value="CANCELAR">Cancelar pedido</button>
			</form>
		</section>
	</div>
</main>
</body>
</html>
````

- [ ] **Passo 5: rodar a suíte completa**

Rodar: `caffeinate -i ./mvnw -B verify`

Esperado: 1.026 testes, nenhuma falha.

- [ ] **Passo 6: estragar cada proteção e ver os testes acusarem**

Fazer uma mudança por vez em uma cópia temporária do projeto, rodar a classe indicada e descartar a cópia.

| Mudança temporária | Teste que precisa falhar |
|---|---|
| Desligar o CSRF na cadeia `panel` de `WebSecurity` | `WebSecurityTest.refusesFormsSentByAnotherSite` |
| Trocar `denyAll()` por `permitAll()` em `WebSecurity` | `WebSecurityTest.deniesRoutesNobodyOpened` |
| Devolver sempre `order.address()` em `viewForCustomer` | `ViewOrderTest.hidesTheAddressAfterTheRelease` e outros |
| Apagar o `.list()` de `countByStatus` | `OrderListsTest.givesEachConnectionBackToTheDatabasePool` |
| Apagar `and h.actor = 'CLIENTE'` de `numbers` | `PanelNumbersTest.countsOnlyWhatEachNumberPromises` |

- [ ] **Passo 7: commit**

```bash
git status --short src/main | wc -l
git add -A && git commit -m "Let the shop decide on an order and see what happened to it"
```

Esperado: 7 na contagem, que são os 4 arquivos mudados e os 3 criados.

---

### Tarefa 7: Conferir no navegador

Os testes leem o HTML, mas não veem a tela. No protótipo, a lista no celular estava ilegível com todos os testes verdes, e só a foto mostrou.

- [ ] **Passo 1: subir a aplicação**

```bash
cd ~/dev/naporta && source .local/env.sh
NAPORTA_SCHEDULING_MESSAGESEVERY=1s NAPORTA_SCHEDULING_DEADLINESEVERY=1s ./mvnw spring-boot:run 2>&1 | tee .local/stage3.log
```

Esperado: `Started NaportaApplication`. Se faltar a senha do painel no `.env`, a aplicação não inicia e cita `naporta.panel`.

- [ ] **Passo 2: criar três pedidos e vencer o prazo de um, em outro terminal**

```bash
cd ~/dev/naporta && source .local/env.sh && KEY=$(grep '^NAPORTA_API_KEY=' .env | cut -d= -f2)
db() { docker compose exec -T postgres psql -U naporta -d naporta -Atc "$1"; }
order() { curl -sS -o /dev/null -w '%{http_code}\n' -H "X-Api-Key: $KEY" -H 'Content-Type: application/json' http://localhost:8080/api/orders -d '{"number":"'$1'","customerName":"Zuleica","customerPhone":"00955554444","items":[{"description":"Luminária","quantity":1}],"totalCents":15990,"freightOutCents":2350,"freightReturnCents":2350,"address":{"street":"Rua Inventada","streetNumber":"777","district":"Centro","postalCode":"00000-000","city":"Cidade Exemplo","state":"SC"}}'; }
order V-1; order V-2; order V-3; sleep 3
db "update messages set sent_at = sent_at - interval '26 hours' where order_id = (select id from orders where number = 'V-3')"
sleep 3; db "select number, status from orders where number like 'V-%' order by number"
db "select 'http://localhost:8080/c/' || token from orders where number in ('V-1', 'V-2') order by number"
```

Esperado: três vezes 201, `UPDATE 1`, `V-1|AGUARDANDO`, `V-2|AGUARDANDO`, `V-3|SEM_RESPOSTA` e dois links.

- [ ] **Passo 3: percorrer as telas**

Usar 390 pixels de largura para o cliente e 1280 para o painel, repetir o painel em 390, e ver tudo em aparência clara e escura. A senha do painel está no `.env`.

| Onde | O que fazer | O que precisa acontecer |
|---|---|---|
| Link de `V-1` | Corrigir o endereço com CEP `123` | Aviso no campo, e o resto continua digitado |
| Link de `V-1` | Corrigir com `00000-001` e confirmar | "Pedido confirmado", com o endereço novo |
| Link de `V-2` | "Não quero mais" e depois "Sim, cancelar" | "Pedido cancelado", sem endereço |
| `/c/inventado` | Abrir | "Não encontramos esta página" |
| `/` | Entrar com senha errada e depois com a certa | Aviso e, em seguida, a lista "Sem resposta" com `V-3` |
| Pedido `V-3` | Cancelar sem motivo | "Preencha este campo." |
| Pedido `V-3` | Confirmar com motivo | Situação "Confirmado" e o motivo no histórico |
| Barra lateral | Trocar a aparência e recarregar | A escolha continua |
| Barra lateral | Sair e abrir `/panel/orders` | Volta para o login |

Em cada tela, conferir também: nada cortado nem espremido, nenhuma rolagem para o lado e nenhum erro de bloqueio no console. Passar o verificador de acessibilidade axe. No protótipo ele aprovou todas as telas.

- [ ] **Passo 4: procurar dados pessoais nos registros**

```bash
PASS=$(grep '^NAPORTA_PANEL_PASSWORD=' .env | cut -d= -f2)
grep -cE "Zuleica|00955554444|Rua Inventada|/c/|$KEY|$PASS" .local/stage3.log
```

Esperado: 0. Depois, parar a aplicação com Ctrl+C.

- [ ] **Passo 5: revisão**

Rodar `/code-review` no diff da branch, corrigir os achados confirmados com um teste para cada um e repetir `caffeinate -i ./mvnw -B verify`.

- [ ] **Passo 6: mostrar as telas ao Gustavo e pedir o OK para juntar com `main`**

Enviar fotos do cliente, da lista e do pedido, nas duas aparências. Só depois do OK:

```bash
git checkout main && git merge --no-ff feat/customer-page-and-panel -m "Merge the customer page and shop panel"
git branch -d feat/customer-page-and-panel && colima stop
```

---

## O que fica para a etapa 4

| Item do desenho | Observação |
|---|---|
| Perfil `demo`, com 1.000 pedidos fictícios e celular simulado | O painel já divide listas longas em páginas de 50 |
| README em inglês, com imagens | As fotos da Tarefa 7 servem de base |
| Revisão e publicação | Só com o OK do Gustavo |
