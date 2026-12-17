package at.studgrade.submission.api;

import jakarta.validation.constraints.NotBlank;

public record CreateSubmissionRequest(@NotBlank String assignmentId, @NotBlank String studentId) {
}
