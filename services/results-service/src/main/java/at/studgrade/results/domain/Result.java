package at.studgrade.results.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * One row per submission. submissionId as primary key makes storing idempotent.
 * PENDING when the submission was created, JUDGED as soon as the judge-worker's result arrived.
 */
@Entity
@Table(name = "results")
public class Result {

    public static final String PENDING = "PENDING";
    public static final String JUDGED = "JUDGED";

    @Id
    private UUID submissionId;
    private String assignmentId;
    private String studentId;
    private String status;
    private Instant receivedAt;

    private String verdict;
    private int passed;
    private int total;
    /** Per-test-case results as JSON (kept as one document, it is only ever read as a whole). */
    @Column(columnDefinition = "text")
    private String testCasesJson;
    @Column(columnDefinition = "text")
    private String compileOutput;
    private String workerId;
    private Instant judgedAt;

    protected Result() {
        // for JPA
    }

    public Result(UUID submissionId, String assignmentId, String studentId) {
        this.submissionId = submissionId;
        this.assignmentId = assignmentId;
        this.studentId = studentId;
        this.status = PENDING; // no verdict yet
        this.receivedAt = Instant.now();
    }

    public void judged(String verdict, int passed, int total, String testCasesJson, String compileOutput,
                       String workerId, Instant judgedAt) {
        this.status = JUDGED;
        this.verdict = verdict;
        this.passed = passed;
        this.total = total;
        this.testCasesJson = testCasesJson;
        this.compileOutput = compileOutput;
        this.workerId = workerId;
        this.judgedAt = judgedAt;
    }

    public boolean isJudged() { return JUDGED.equals(status); }

    public UUID getSubmissionId() { return submissionId; }
    public String getAssignmentId() { return assignmentId; }
    public String getStudentId() { return studentId; }
    public String getStatus() { return status; }
    public Instant getReceivedAt() { return receivedAt; }
    public String getVerdict() { return verdict; }
    public int getPassed() { return passed; }
    public int getTotal() { return total; }
    public String getTestCasesJson() { return testCasesJson; }
    public String getCompileOutput() { return compileOutput; }
    public String getWorkerId() { return workerId; }
    public Instant getJudgedAt() { return judgedAt; }
}
