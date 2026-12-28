package dev.podeenviar.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import dev.podeenviar.TestcontainersConfiguration;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "podeenviar.scheduling.enabled=false")
@ActiveProfiles("demo")
@Import(TestcontainersConfiguration.class)
@DirtiesContext
class DemoTabTest {

	@LocalServerPort
	private int port;

	private final HttpClient browser = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

	@Test
	void keepsWorkingInATabOpenedBeforeTheLogin() throws Exception {
		var tab = get("/demo").body();
		var login = post("/panel/login", get("/panel/login").body(), "&username=loja&password=demonstracao");
		assertThat(login.headers().firstValue("Location").orElseThrow()).endsWith("/panel/orders");

		assertThat(post("/demo/orders", tab, "").statusCode()).isEqualTo(302);
	}

	private HttpResponse<String> get(String path) throws IOException, InterruptedException {
		return browser.send(HttpRequest.newBuilder(at(path)).build(), BodyHandlers.ofString());
	}

	private HttpResponse<String> post(String path, String page, String fields)
			throws IOException, InterruptedException {
		var token = page.split("name=\"_csrf\" value=\"")[1].split("\"")[0];
		var form = "_csrf=" + URLEncoder.encode(token, StandardCharsets.UTF_8) + fields;
		return browser.send(HttpRequest.newBuilder(at(path))
			.header("Content-Type", "application/x-www-form-urlencoded")
			.POST(BodyPublishers.ofString(form))
			.build(), BodyHandlers.ofString());
	}

	private URI at(String path) {
		return URI.create("http://127.0.0.1:" + port + path);
	}

}
