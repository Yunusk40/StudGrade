package at.studgrade.results.api;

import at.studgrade.results.domain.ResultRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/results")
public class ResultController {

    private final ResultRepository repository;
    private final ResultStream stream;
    private final JsonMapper json;

    public ResultController(ResultRepository repository, ResultStream stream, JsonMapper json) {
        this.repository = repository;
        this.stream = stream;
        this.json = json;
    }

    @GetMapping("/{submissionId}")
    public ResponseEntity<ResultView> get(@PathVariable UUID submissionId) {
        return ResponseEntity.of(repository.findById(submissionId).map(r -> ResultView.of(r, json)));
    }

    /** All results of an assignment, newest first (basis for the teacher overview, FA-10). */
    @GetMapping
    public List<ResultView> byAssignment(@RequestParam String assignmentId) {
        return repository.findByAssignmentIdOrderByReceivedAtDesc(assignmentId).stream()
                .map(r -> ResultView.of(r, json))
                .toList();
    }

    /** Live updates for one submission (Server-Sent Events). */
    @GetMapping(path = "/{submissionId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable UUID submissionId) {
        return stream.subscribe(submissionId, repository.findById(submissionId).orElse(null));
    }
}
