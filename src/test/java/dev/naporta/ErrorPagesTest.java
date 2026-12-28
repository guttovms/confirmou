package dev.naporta;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import jakarta.servlet.RequestDispatcher;

@WithMockUser
class ErrorPagesTest extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@ParameterizedTest
	@CsvSource({ "/c/codigo/,404", "/c/codigo/outra,404", "/panel/pedidos,404", "/panel/orders?page=abc,400" })
	void leavesWrongAddressesToTheErrorPage(String address, int status) {
		var answer = mvc.get().uri(address).accept(MediaType.TEXT_HTML).exchange();

		assertThat(answer).hasStatus(status);
		assertThat(answer.getResponse().isCommitted()).isTrue();
		assertThat(answer.getResponse().getContentType()).isNull();
	}

	@ParameterizedTest
	@CsvSource({ "400,Não encontramos esta página", "404,Não encontramos esta página", "405,Não encontramos esta página",
			"403,Esta página não está disponível", "500,Algo deu errado" })
	void explainsEachErrorInHtml(int status, String title) {
		assertThat(mvc.get()
			.uri("/error")
			.accept(MediaType.TEXT_HTML)
			.requestAttr(RequestDispatcher.ERROR_STATUS_CODE, status)).hasStatus(status)
			.bodyText()
			.contains("<h1>" + title + "</h1>");
	}

	@Test
	void keepsAnsweringTheApiInJson() {
		assertThat(mvc.post()
			.uri("/api/orders")
			.header("X-Api-Key", API_KEY)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{")).hasStatus(400).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
	}

}
