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
