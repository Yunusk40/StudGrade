package at.studgrade.judge.messaging;

import at.studgrade.judge.judging.Judge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Takes one job at a time (prefetch 1). The message is acknowledged only after the result was published:
 * if the worker dies in between (kill -9), RabbitMQ delivers the job to another worker (QS-04).
 * The job can therefore run twice; the results-service stores results idempotently.
 */
@Component
public class JobListener {

    private static final Logger log = LoggerFactory.getLogger(JobListener.class);

    private final Judge judge;
    private final RabbitTemplate rabbitTemplate;

    public JobListener(Judge judge, RabbitTemplate rabbitTemplate) {
        this.judge = judge;
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(queues = MessagingConfig.JOB_QUEUE)
    public void onJob(SubmissionCreatedEvent job) {
        log.info("Judging submission {} (assignment {})", job.submissionId(), job.assignmentId());
        long start = System.currentTimeMillis();
        JudgeResultEvent result = judge.judge(job);
        rabbitTemplate.convertAndSend(MessagingConfig.RESULTS_EXCHANGE, MessagingConfig.ROUTING_KEY_JUDGED, result);
        log.info("Submission {} -> {} ({}/{} passed) in {} ms", job.submissionId(), result.verdict(),
                result.passed(), result.total(), System.currentTimeMillis() - start);
    }
}
