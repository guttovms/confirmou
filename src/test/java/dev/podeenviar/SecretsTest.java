package dev.podeenviar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import dev.podeenviar.api.PodeEnviarProperties;

@ExtendWith(OutputCaptureExtension.class)
class SecretsTest {

	@ParameterizedTest
	@CsvSource({ "segredo,0123456789abcdef0123456789abcdef,podeenviar.panel.password",
			"segredo-com-acentuação,0123456789abcdef0123456789abcdef,podeenviar.panel.password",
			"uma-senha-comprida,segredo-curto,podeenviar.api-key" })
	void namesTheRefusedSecretWithoutPrintingIt(String password, String apiKey, String refused, CapturedOutput output) {
		var application = new SpringApplicationBuilder(Settings.class).web(WebApplicationType.NONE);

		assertThatException().isThrownBy(() -> application.run("--podeenviar.panel.username=loja",
				"--podeenviar.panel.password=" + password, "--podeenviar.api-key=" + apiKey));

		assertThat(output).contains("APPLICATION FAILED TO START", refused + " precisa ter").doesNotContain("segredo");
	}

	@EnableConfigurationProperties({ PanelProperties.class, PodeEnviarProperties.class })
	static class Settings {

	}

}
