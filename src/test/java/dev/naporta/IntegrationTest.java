package dev.naporta;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

import dev.naporta.message.RecordingChannel;

@SpringBootTest(properties = { "naporta.api-key=" + IntegrationTest.API_KEY, "naporta.scheduling.enabled=false" })
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestClock.class, RecordingChannel.class })
public abstract class IntegrationTest {

	protected static final String API_KEY = "test-key-test-key-test-key-test-key";

}
