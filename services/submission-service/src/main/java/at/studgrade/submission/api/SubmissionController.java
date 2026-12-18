package at.studgrade.submission.api;

import at.studgrade.submission.domain.Submission;
import at.studgrade.submission.domain.SubmissionRepository;
import at.studgrade.submission.messaging.SubmissionEventPublisher;
import at.studgrade.submission.storage.CodeStorage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/submissions")
public class SubmissionController {

    private final SubmissionRepository repository;
    private final SubmissionEventPublisher publisher;
    private final CodeStorage codeStorage;

    public SubmissionController(SubmissionRepository repository, SubmissionEventPublisher publisher,
                                CodeStorage codeStorage) {
        this.repository = repository;
        this.publisher = publisher;
        this.codeStorage = codeStorage;
    }

    /**
     * FA-05: upload a Python file (multipart/form-data). Order: file to MinIO, metadata to PostgreSQL
     * (status QUEUED), job event to RabbitMQ, answer immediately with 202 and the submission id.
     * Note: the three steps are not atomic yet (later: transactional outbox).
     */
    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SubmissionResponse create(@RequestParam String assignmentId,
                                     @RequestParam String studentId,
                                     @RequestPart("file") MultipartFile file) throws IOException {
        if (assignmentId.isBlank() || studentId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "assignmentId and studentId are required");
        }
        if (file.isEmpty() || file.getOriginalFilename() == null || !file.getOriginalFilename().endsWith(".py")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "a non-empty .py file is required (MVP: Python only)");
        }

        UUID id = UUID.randomUUID();
        String objectKey = codeStorage.store(id, file.getBytes());
        Submission submission = repository.save(new Submission(id, assignmentId, studentId, "python", objectKey));
        publisher.publishCreated(submission);
        return new SubmissionResponse(submission.getId(), submission.getStatus());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Submission> get(@PathVariable UUID id) {
        return ResponseEntity.of(repository.findById(id));
    }
}
