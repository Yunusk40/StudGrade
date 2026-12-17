package at.studgrade.results.messaging;

import at.studgrade.results.domain.Result;
import at.studgrade.results.domain.ResultRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class SubmissionCreatedListener {

    private static final Logger log = LoggerFactory.getLogger(SubmissionCreatedListener.class);

    private final ResultRepository repository;

    public SubmissionCreatedListener(ResultRepository repository) {
        this.repository = repository;
    }

    @RabbitListener(queues = MessagingConfig.QUEUE)
    public void onSubmissionCreated(SubmissionCreatedEvent event) {
        // Idempotent: a redelivered message for the same submission is ignored
        if (repository.existsById(event.submissionId())) {
            log.info("Duplicate message for submission {}, ignored", event.submissionId());
            return;
        }
        repository.save(new Result(event.submissionId(), event.assignmentId(), event.studentId()));
        log.info("Stored result entry for submission {}", event.submissionId());
    }
}
