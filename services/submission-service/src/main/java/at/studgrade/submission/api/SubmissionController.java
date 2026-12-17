package at.studgrade.submission.api;

import at.studgrade.submission.domain.Submission;
import at.studgrade.submission.domain.SubmissionRepository;
import at.studgrade.submission.messaging.SubmissionEventPublisher;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/submissions")
public class SubmissionController {

    private final SubmissionRepository repository;
    private final SubmissionEventPublisher publisher;

    public SubmissionController(SubmissionRepository repository, SubmissionEventPublisher publisher) {
        this.repository = repository;
        this.publisher = publisher;
    }

    /**
     * Stores the submission (status QUEUED), publishes an event and answers immediately with 202.
     * Note: DB save and publish are not atomic yet (later: transactional outbox).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionResponse create(@Valid @RequestBody CreateSubmissionRequest request) {
        Submission submission = repository.save(new Submission(request.assignmentId(), request.studentId()));
        publisher.publishCreated(submission);
        return new SubmissionResponse(submission.getId(), submission.getStatus());
    }
}
