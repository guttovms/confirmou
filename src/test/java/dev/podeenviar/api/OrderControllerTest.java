package dev.podeenviar.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.podeenviar.IntegrationTest;
import dev.podeenviar.order.Orders;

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

	@Test
	void pointsToTheReasonWhenItDoesNotMatchTheResult() {
		var number = create();

		for (var body : List.of("""
				{"result": "devolvido"}""", """
				{"result": "entregue", "reason": "recusa"}""")) {
			assertThat(post("/" + number + "/result", body)).bodyJson()
				.extractingPath("$.errors[*].field")
				.asArray()
				.containsExactly("reason");
		}
	}

	@Test
	void refusesAmountsWithDecimals() {
		assertThat(post("", ORDER.formatted(Orders.number(), 15990).replace("15990", "159.90"))).hasStatus(400);
		assertThat(post("", ORDER.formatted(Orders.number(), 15990).replace("\"quantity\": 1", "\"quantity\": 1.9")))
			.hasStatus(400);
	}

	@Test
	void refusesNumbersInPlaceOfNames() {
		var number = create();

		assertThat(post("/" + number + "/decision", """
				{"decision": 1, "reason": "x"}""")).hasStatus(400);
		assertThat(post("/" + number + "/result", """
				{"result": 0}""")).hasStatus(400);
		assertThat(get("/" + number)).bodyJson().extractingPath("$.status").isEqualTo("aguardando");
	}

	@ParameterizedTest
	@ValueSource(strings = { "Maria", "Luminária de mesa", "Rua das Flores", "\"100", "Centro", "Cidade Exemplo" })
	void refusesInvisibleCharactersInText(String text) {
		assertThat(post("", ORDER.formatted(Orders.number(), 15990).replace(text, text + "\\u0000"))).hasStatus(400);
	}

	@Test
	void refusesInvisibleCharactersInTheReason() {
		assertThat(post("/" + create() + "/decision", """
				{"decision": "confirmar", "reason": "x\\u0000"}""")).hasStatus(400);
	}

	@Test
	void saysWhichFieldsAreWrongWithoutRepeatingThem() {
		var answer = post("", ORDER.formatted(Orders.number(), 15990)
			.replace("00900000000", "telefone-da-maria")
			.replace("00000-000", "cep-da-maria"));

		assertThat(answer).hasStatus(400);
		assertThat(answer).bodyJson()
			.extractingPath("$.errors[*].field")
			.asArray()
			.containsExactly("address.postalCode", "customerPhone");
		assertThat(answer).bodyText().contains("deve corresponder").doesNotContain("da-maria");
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
