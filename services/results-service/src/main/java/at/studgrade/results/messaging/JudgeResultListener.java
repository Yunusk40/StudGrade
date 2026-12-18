package at.studgrade.results.messaging;

import at.studgrade.results.api.ResultStream;
import at.studgrade.results.domain.Result;
import at.studgrade.results.domain.ResultRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class JudgeResultListener {

    private static final Logger log = LoggerFactory.getLogger(JudgeResultListener.class);

    private final ResultRepository repository;
    private final ResultStream stream;
    private final JsonMapper json;

    public JudgeResultListener(ResultRepository repository, ResultStream stream, JsonMapper json) {
        this.repository = repository;
        this.stream = stream;
        this.json = json;
    }

    /**
     * Idempotent: the first result of a submission wins, every further one (redelivery, a job that ran twice)
     * is ignored. If the result is faster than the "submission.created" event, the row is created here.
     */
    @RabbitListener(queues = MessagingConfig.JUDGED_QUEUE)
    public void onJudged(JudgeResultEvent event) {
        Result result = repository.findById(event.submissionId())
                .orElseGet(() -> new Result(event.submissionId(), event.assignmentId(), event.studentId()));
        if (result.isJudged()) {
            log.info("Duplicate result for submission {} (worker {}), ignored", event.submissionId(), event.workerId());
            return;
        }
        result.judged(event.verdict(), event.passed(), event.total(), json.writeValueAsString(event.testCases()),
                event.compileOutput(), event.workerId(), event.judgedAt());
        repository.save(result);
        log.info("Submission {} judged: {} ({}/{})", event.submissionId(), event.verdict(), event.passed(), event.total());
        stream.publish(result);
    }
}
