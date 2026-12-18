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
    private String language;
    /** Where the code lies in MinIO (bucket "submissions"). */
    private String codeObjectKey;
    @Enumerated(EnumType.STRING)
    private SubmissionStatus status;
    private Instant createdAt;

    protected Submission() {
        // for JPA
    }

    public Submission(UUID id, String assignmentId, String studentId, String language, String codeObjectKey) {
        this.id = id;
        this.assignmentId = assignmentId;
        this.studentId = studentId;
        this.language = language;
        this.codeObjectKey = codeObjectKey;
        this.status = SubmissionStatus.QUEUED;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getAssignmentId() { return assignmentId; }
    public String getStudentId() { return studentId; }
    public String getLanguage() { return language; }
    public String getCodeObjectKey() { return codeObjectKey; }
    public SubmissionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
