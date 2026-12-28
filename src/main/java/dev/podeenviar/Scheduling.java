package dev.podeenviar;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import dev.podeenviar.deadline.DeadlineJob;
import dev.podeenviar.message.MessageSender;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("podeenviar.scheduling.enabled")
class Scheduling {

	private final MessageSender sender;

	private final DeadlineJob deadlines;

	Scheduling(MessageSender sender, DeadlineJob deadlines) {
		this.sender = sender;
		this.deadlines = deadlines;
	}

	@Scheduled(fixedDelayString = "${podeenviar.scheduling.messages-every}")
	void sendMessages() {
		sender.sendDue();
	}

	@Scheduled(fixedDelayString = "${podeenviar.scheduling.deadlines-every}")
	void applyDeadlines() {
		deadlines.apply();
	}

}
