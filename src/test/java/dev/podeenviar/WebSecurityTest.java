package dev.podeenviar;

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

	@ParameterizedTest
	@ValueSource(strings = { "/actuator", "/demo", "/demo/orders" })
	void deniesRoutesNobodyOpened(String path) {
		assertThat(mvc.get().uri(path)).hasStatus(403);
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
	@CsvSource({ "'',uma-senha-comprida,false", "loja,'',false", "loja,curta,false", "loja,uma-senha-comprida,true",
			"loja,senha-com-acentuação,false", "joão,uma-senha-comprida,false" })
	void startsOnlyWithAUserAndAStrongPassword(String username, String password, boolean starts) {
		new ApplicationContextRunner().withUserConfiguration(Settings.class)
			.withPropertyValues("podeenviar.panel.username=" + username, "podeenviar.panel.password=" + password)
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
