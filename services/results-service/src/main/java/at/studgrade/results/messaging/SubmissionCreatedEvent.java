package at.studgrade.results.messaging;

import java.time.Instant;
import java.util.UUID;

/** Own copy of the message contract (no shared code between services). */
public record SubmissionCreatedEvent(UUID submissionId, String assignmentId, String studentId, Instant createdAt) {
}
