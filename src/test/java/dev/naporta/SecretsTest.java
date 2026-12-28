package dev.naporta;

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

import dev.naporta.api.NaportaProperties;

@ExtendWith(OutputCaptureExtension.class)
class SecretsTest {

	@ParameterizedTest
	@CsvSource({ "segredo,0123456789abcdef0123456789abcdef,naporta.panel.password",
			"segredo-com-acentuação,0123456789abcdef0123456789abcdef,naporta.panel.password",
			"uma-senha-comprida,segredo-curto,naporta.api-key" })
	void namesTheRefusedSecretWithoutPrintingIt(String password, String apiKey, String refused, CapturedOutput output) {
		var application = new SpringApplicationBuilder(Settings.class).web(WebApplicationType.NONE);

		assertThatException().isThrownBy(() -> application.run("--naporta.panel.username=loja",
				"--naporta.panel.password=" + password, "--naporta.api-key=" + apiKey));

		assertThat(output).contains("APPLICATION FAILED TO START", refused + " precisa ter").doesNotContain("segredo");
	}

	@EnableConfigurationProperties({ PanelProperties.class, NaportaProperties.class })
	static class Settings {

	}

}
