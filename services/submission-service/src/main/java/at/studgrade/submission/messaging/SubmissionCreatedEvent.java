package at.studgrade.submission.messaging;

import java.time.Instant;
import java.util.UUID;

/** Message contract: published to exchange "studgrade.submissions" with routing key "submission.created". */
public record SubmissionCreatedEvent(UUID submissionId, String assignmentId, String studentId, Instant createdAt) {
}
