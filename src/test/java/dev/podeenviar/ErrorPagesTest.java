package dev.podeenviar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import jakarta.servlet.RequestDispatcher;

@WithMockUser
@ExtendWith(OutputCaptureExtension.class)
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

	@ParameterizedTest
	@CsvSource({ "/c/codigo-secreto/,404", "/c/codigo-secreto/outra,404", "/c/codigo-secreto/address/outra,404",
			"/panel/orders?page=codigo-secreto,400" })
	void keepsWrongAddressesOutOfTheLog(String address, int status, CapturedOutput log) {
		assertThat(mvc.get().uri(address)).hasStatus(status);
		assertThat(mvc.put().uri("/c/codigo-secreto").with(csrf())).hasStatus(405);

		assertThat(log).doesNotContain("codigo-secreto");
	}

	@ParameterizedTest
	@CsvSource({ "POST,/api/orders,400", "GET,/api/orders,405", "GET,/api/orders/1/release,405", "GET,/api/inventado,404" })
	void keepsExplainingApiErrorsInJson(HttpMethod method, String address, int status) {
		assertThat(mvc.method(method)
			.uri(address)
			.header("X-Api-Key", API_KEY)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{")).hasStatus(status)
			.hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
			.bodyJson()
			.extractingPath("$.detail")
			.asString()
			.isNotBlank();
	}

}
