package dev.naporta;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import dev.naporta.deadline.DeadlineJob;
import dev.naporta.message.MessageSender;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("naporta.scheduling.enabled")
class Scheduling {

	private final MessageSender sender;

	private final DeadlineJob deadlines;

	Scheduling(MessageSender sender, DeadlineJob deadlines) {
		this.sender = sender;
		this.deadlines = deadlines;
	}

	@Scheduled(fixedDelayString = "${naporta.scheduling.messages-every}")
	void sendMessages() {
		sender.sendDue();
	}

	@Scheduled(fixedDelayString = "${naporta.scheduling.deadlines-every}")
	void applyDeadlines() {
		deadlines.apply();
	}

}
