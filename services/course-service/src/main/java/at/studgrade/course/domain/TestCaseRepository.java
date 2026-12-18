package at.studgrade.course.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TestCaseRepository extends JpaRepository<TestCase, Long> {

    List<TestCase> findByAssignmentIdOrderByName(UUID assignmentId);

    long countByAssignmentId(UUID assignmentId);
}
