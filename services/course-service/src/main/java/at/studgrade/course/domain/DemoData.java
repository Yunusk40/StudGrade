package at.studgrade.course.domain;

import at.studgrade.course.storage.TestCaseStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Creates the buckets and one demo assignment on startup, so the system can be tried right away (QS-14). */
@Component
public class DemoData {

    public static final UUID DEMO_ASSIGNMENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final AssignmentService service;
    private final AssignmentRepository assignments;
    private final TestCaseStorage storage;

    public DemoData(AssignmentService service, AssignmentRepository assignments, TestCaseStorage storage) {
        this.service = service;
        this.assignments = assignments;
        this.storage = storage;
    }

    @EventListener(ApplicationReadyEvent.class)
    void seed() throws Exception {
        storage.ensureBucket();
        if (assignments.existsById(DEMO_ASSIGNMENT_ID)) {
            return;
        }
        service.create(DEMO_ASSIGNMENT_ID, "Summe zweier Zahlen",
                "Lies zwei ganze Zahlen a und b (eine Zeile, durch Leerzeichen getrennt) und gib a + b aus.",
                2000, 64);
        service.addTestCase(DEMO_ASSIGNMENT_ID, "1 2\n", "3\n", false);
        service.addTestCase(DEMO_ASSIGNMENT_ID, "-5 5\n", "0\n", false);
        service.addTestCase(DEMO_ASSIGNMENT_ID, "1000000000 1000000000\n", "2000000000\n", true);
        log.info("Created demo assignment {}", DEMO_ASSIGNMENT_ID);
    }
}
