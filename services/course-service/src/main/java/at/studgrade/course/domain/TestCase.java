package at.studgrade.course.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** Metadata of a test case. Input and expected output are stored in MinIO as "<name>.in" / "<name>.out". */
@Entity
@Table(name = "test_cases")
public class TestCase {

    @Id
    @GeneratedValue
    private Long id;
    private UUID assignmentId;
    /** e.g. "01"; files: testcases/<assignmentId>/01.in and 01.out */
    private String name;
    private boolean hidden;

    protected TestCase() {
        // for JPA
    }

    public TestCase(UUID assignmentId, String name, boolean hidden) {
        this.assignmentId = assignmentId;
        this.name = name;
        this.hidden = hidden;
    }

    public UUID getAssignmentId() { return assignmentId; }
    public String getName() { return name; }
    public boolean isHidden() { return hidden; }
}
