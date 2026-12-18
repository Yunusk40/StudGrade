package at.studgrade.results.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.UUID;

/**
 * Own copy of the message contract (no shared code between services).
 * Only the fields this service needs; new fields of the producer are ignored (tolerant reader).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SubmissionCreatedEvent(UUID submissionId, String assignmentId, String studentId, Instant createdAt) {
}
