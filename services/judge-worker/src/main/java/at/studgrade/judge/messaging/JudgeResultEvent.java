package at.studgrade.judge.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Message contract: published to exchange "studgrade.results" with routing key "result.judged".
 * Consumer: results-service. May arrive more than once (redelivery), so the consumer must be idempotent.
 */
public record JudgeResultEvent(UUID submissionId, String assignmentId, String studentId,
                               String verdict, int passed, int total,
                               List<TestCaseResult> testCases, String compileOutput,
                               String workerId, Instant judgedAt) {

    /** expectedOutput/actualOutput/stderr are null for hidden test cases. */
    public record TestCaseResult(String name, String verdict, long timeMs, boolean hidden,
                                 String expectedOutput, String actualOutput, String stderr) {
    }
}
