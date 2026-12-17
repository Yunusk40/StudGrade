package at.studgrade.submission.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "submissions")
public class Submission {

    @Id
    private UUID id;
    private String assignmentId;
    private String studentId;
    @Enumerated(EnumType.STRING)
    private SubmissionStatus status;
    private Instant createdAt;

    protected Submission() {
        // for JPA
    }

    public Submission(String assignmentId, String studentId) {
        this.id = UUID.randomUUID();
        this.assignmentId = assignmentId;
        this.studentId = studentId;
        this.status = SubmissionStatus.QUEUED;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getAssignmentId() { return assignmentId; }
    public String getStudentId() { return studentId; }
    public SubmissionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
