package at.studgrade.results.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One row per submission. submissionId as primary key makes storing idempotent. */
@Entity
@Table(name = "results")
public class Result {

    @Id
    private UUID submissionId;
    private String assignmentId;
    private String studentId;
    private String status;
    private Instant receivedAt;

    protected Result() {
        // for JPA
    }

    public Result(UUID submissionId, String assignmentId, String studentId) {
        this.submissionId = submissionId;
        this.assignmentId = assignmentId;
        this.studentId = studentId;
        this.status = "PENDING"; // no verdict yet, judge-worker comes later
        this.receivedAt = Instant.now();
    }

    public UUID getSubmissionId() { return submissionId; }
    public String getAssignmentId() { return assignmentId; }
    public String getStudentId() { return studentId; }
    public String getStatus() { return status; }
    public Instant getReceivedAt() { return receivedAt; }
}
