package at.studgrade.course.api;

import at.studgrade.course.domain.Assignment;
import at.studgrade.course.domain.AssignmentRepository;
import at.studgrade.course.domain.AssignmentService;
import at.studgrade.course.domain.TestCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/assignments")
public class AssignmentController {

    public record CreateAssignmentRequest(@NotBlank String title, String description,
                                          @Min(100) @Max(10000) int timeLimitMs,
                                          @Min(16) @Max(512) int memoryLimitMb) {
    }

    public record CreateTestCaseRequest(@NotNull String input, @NotNull String expectedOutput, boolean hidden) {
    }

    /** Hidden test cases (FA-11) are listed without input and expected output. */
    public record TestCaseView(String name, boolean hidden, String input, String expectedOutput) {
    }

    private final AssignmentService service;
    private final AssignmentRepository assignments;

    public AssignmentController(AssignmentService service, AssignmentRepository assignments) {
        this.service = service;
        this.assignments = assignments;
    }

    @GetMapping
    public List<Assignment> list() {
        return assignments.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Assignment> get(@PathVariable UUID id) {
        return ResponseEntity.of(assignments.findById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Assignment create(@Valid @RequestBody CreateAssignmentRequest request) {
        return service.create(UUID.randomUUID(), request.title(), request.description(),
                request.timeLimitMs(), request.memoryLimitMb());
    }

    @PostMapping("/{id}/testcases")
    @ResponseStatus(HttpStatus.CREATED)
    public TestCaseView addTestCase(@PathVariable UUID id, @Valid @RequestBody CreateTestCaseRequest request) {
        try {
            TestCase tc = service.addTestCase(id, request.input(), request.expectedOutput(), request.hidden());
            return new TestCaseView(tc.getName(), tc.isHidden(), request.input(), request.expectedOutput());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        }
    }

    @GetMapping("/{id}/testcases")
    public List<TestCaseView> testCases(@PathVariable UUID id) {
        return service.testCases(id).stream()
                .map(tc -> tc.isHidden()
                        ? new TestCaseView(tc.getName(), true, null, null)
                        : new TestCaseView(tc.getName(), false,
                                service.readFile(id, tc.getName() + ".in"),
                                service.readFile(id, tc.getName() + ".out")))
                .toList();
    }
}
