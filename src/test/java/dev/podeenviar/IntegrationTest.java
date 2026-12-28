package dev.podeenviar;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

import dev.podeenviar.message.RecordingChannel;

@SpringBootTest(properties = { "podeenviar.api-key=" + IntegrationTest.API_KEY, "podeenviar.scheduling.enabled=false",
		"podeenviar.panel.username=loja", "podeenviar.panel.password=" + IntegrationTest.PANEL_PASSWORD })
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestClock.class, RecordingChannel.class })
public abstract class IntegrationTest {

	protected static final String API_KEY = "test-key-test-key-test-key-test-key";

	protected static final String PANEL_PASSWORD = "senha-de-teste";

}
