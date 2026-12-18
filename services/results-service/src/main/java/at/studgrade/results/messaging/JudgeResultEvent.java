package at.studgrade.results.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Own copy of the judge-worker's result contract (exchange "studgrade.results", key "result.judged"). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JudgeResultEvent(UUID submissionId, String assignmentId, String studentId,
                               String verdict, int passed, int total,
                               List<TestCaseResult> testCases, String compileOutput,
                               String workerId, Instant judgedAt) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TestCaseResult(String name, String verdict, long timeMs, boolean hidden,
                                 String expectedOutput, String actualOutput, String stderr) {
    }
}
