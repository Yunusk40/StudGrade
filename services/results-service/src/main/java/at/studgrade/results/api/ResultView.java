package at.studgrade.results.api;

import at.studgrade.results.domain.Result;
import at.studgrade.results.messaging.JudgeResultEvent.TestCaseResult;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the API and the live stream return. */
public record ResultView(UUID submissionId, String assignmentId, String studentId, String status,
                         String verdict, int passed, int total, List<TestCaseResult> testCases,
                         String compileOutput, String workerId, Instant receivedAt, Instant judgedAt) {

    static ResultView of(Result r, JsonMapper json) {
        List<TestCaseResult> testCases = r.getTestCasesJson() == null
                ? List.of()
                : json.readValue(r.getTestCasesJson(), new TypeReference<List<TestCaseResult>>() { });
        return new ResultView(r.getSubmissionId(), r.getAssignmentId(), r.getStudentId(), r.getStatus(),
                r.getVerdict(), r.getPassed(), r.getTotal(), testCases, r.getCompileOutput(), r.getWorkerId(),
                r.getReceivedAt(), r.getJudgedAt());
    }
}
