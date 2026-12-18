package at.studgrade.submission.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * Message contract: published to exchange "studgrade.submissions" with routing key "submission.created".
 * Consumers: judge-worker (runs the code) and results-service (creates a PENDING entry).
 * language and codeObjectKey were added for the judge-worker; consumers ignore fields they do not need.
 */
public record SubmissionCreatedEvent(UUID submissionId, String assignmentId, String studentId,
                                     String language, String codeObjectKey, Instant createdAt) {
}
