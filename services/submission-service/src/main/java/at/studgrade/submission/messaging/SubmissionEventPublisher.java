package at.studgrade.submission.messaging;

import at.studgrade.submission.domain.Submission;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class SubmissionEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public SubmissionEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishCreated(Submission submission) {
        var event = new SubmissionCreatedEvent(
                submission.getId(), submission.getAssignmentId(), submission.getStudentId(),
                submission.getLanguage(), submission.getCodeObjectKey(), submission.getCreatedAt());
        rabbitTemplate.convertAndSend(MessagingConfig.EXCHANGE, MessagingConfig.ROUTING_KEY_CREATED, event);
    }
}
