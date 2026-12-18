package at.studgrade.judge.judging;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OutputComparatorTest {

    @Test
    void ignoresWindowsLineEndingsTrailingSpacesAndTrailingEmptyLines() {
        assertTrue(OutputComparator.matches("3\n", "3"));
        assertTrue(OutputComparator.matches("1\n2\n", "1  \r\n2\r\n\r\n\n"));
    }

    @Test
    void doesNotIgnoreDifferencesInsideTheOutput() {
        assertFalse(OutputComparator.matches("3\n", "4\n"));
        assertFalse(OutputComparator.matches("1 2\n", "1  2\n"));     // spaces inside a line count
        assertFalse(OutputComparator.matches("1\n2\n", "1\n\n2\n"));  // empty lines in between count
        assertFalse(OutputComparator.matches("3\n", " 3\n"));        // leading spaces count
    }
}
