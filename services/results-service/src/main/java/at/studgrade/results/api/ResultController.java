package at.studgrade.results.api;

import at.studgrade.results.domain.Result;
import at.studgrade.results.domain.ResultRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/results")
public class ResultController {

    private final ResultRepository repository;

    public ResultController(ResultRepository repository) {
        this.repository = repository;
    }

    /** Only to check that the message arrived. */
    @GetMapping("/{submissionId}")
    public ResponseEntity<Result> get(@PathVariable UUID submissionId) {
        return ResponseEntity.of(repository.findById(submissionId));
    }
}
