package at.studgrade.submission.api;

import at.studgrade.submission.domain.SubmissionStatus;

import java.util.UUID;

public record SubmissionResponse(UUID submissionId, SubmissionStatus status) {
}
