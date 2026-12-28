package dev.confirmou;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import dev.confirmou.deadline.DeadlineJob;
import dev.confirmou.message.MessageSender;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("confirmou.scheduling.enabled")
class Scheduling {

	private final MessageSender sender;

	private final DeadlineJob deadlines;

	Scheduling(MessageSender sender, DeadlineJob deadlines) {
		this.sender = sender;
		this.deadlines = deadlines;
	}

	@Scheduled(fixedDelayString = "${confirmou.scheduling.messages-every}")
	void sendMessages() {
		sender.sendDue();
	}

	@Scheduled(fixedDelayString = "${confirmou.scheduling.deadlines-every}")
	void applyDeadlines() {
		deadlines.apply();
	}

}
