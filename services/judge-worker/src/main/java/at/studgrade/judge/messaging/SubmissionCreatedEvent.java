package at.studgrade.judge.messaging;

import java.time.Instant;
import java.util.UUID;

/** Own copy of the message contract of the submission-service (no shared code between services). */
public record SubmissionCreatedEvent(UUID submissionId, String assignmentId, String studentId,
                                     String language, String codeObjectKey, Instant createdAt) {
}
