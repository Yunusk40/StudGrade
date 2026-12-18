package at.studgrade.course.domain;

import at.studgrade.course.storage.TestCaseStorage;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AssignmentService {

    private final AssignmentRepository assignments;
    private final TestCaseRepository testCases;
    private final TestCaseStorage storage;

    public AssignmentService(AssignmentRepository assignments, TestCaseRepository testCases, TestCaseStorage storage) {
        this.assignments = assignments;
        this.testCases = testCases;
        this.storage = storage;
    }

    public Assignment create(UUID id, String title, String description, int timeLimitMs, int memoryLimitMb) {
        Assignment assignment = assignments.save(new Assignment(id, title, description, timeLimitMs, memoryLimitMb));
        writeJudgeConfig(assignment);
        return assignment;
    }

    public TestCase addTestCase(UUID assignmentId, String input, String expectedOutput, boolean hidden) {
        Assignment assignment = assignments.findById(assignmentId)
                .orElseThrow(() -> new IllegalArgumentException("unknown assignment " + assignmentId));
        String name = "%02d".formatted(testCases.countByAssignmentId(assignmentId) + 1);
        storage.putText(assignmentId, name + ".in", input);
        storage.putText(assignmentId, name + ".out", expectedOutput);
        TestCase testCase = testCases.save(new TestCase(assignmentId, name, hidden));
        writeJudgeConfig(assignment);
        return testCase;
    }

    /**
     * The judge-worker reads limits and hidden test cases from MinIO ("assignment.json"),
     * so it never has to call this service synchronously.
     */
    private void writeJudgeConfig(Assignment a) {
        String hidden = testCases.findByAssignmentIdOrderByName(a.getId()).stream()
                .filter(TestCase::isHidden)
                .map(tc -> "\"" + tc.getName() + "\"")
                .collect(Collectors.joining(","));
        storage.putText(a.getId(), "assignment.json",
                "{\"timeLimitMs\":%d,\"memoryLimitMb\":%d,\"hiddenTestCases\":[%s]}"
                        .formatted(a.getTimeLimitMs(), a.getMemoryLimitMb(), hidden));
    }

    public List<TestCase> testCases(UUID assignmentId) {
        return testCases.findByAssignmentIdOrderByName(assignmentId);
    }

    public String readFile(UUID assignmentId, String fileName) {
        return storage.getText(assignmentId, fileName);
    }
}
