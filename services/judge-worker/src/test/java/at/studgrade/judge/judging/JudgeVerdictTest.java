package at.studgrade.judge.judging;

import at.studgrade.judge.sandbox.ExecutionResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JudgeVerdictTest {

    private static ExecutionResult run(int exit, String out, String err, boolean timedOut, boolean oom, boolean tooLarge) {
        return new ExecutionResult(exit, out, err, 10, timedOut, oom, tooLarge);
    }

    @Test
    void verdicts() {
        assertEquals(Verdict.ACCEPTED, Judge.verdictOf(run(0, "3\n", "", false, false, false), "3\n"));
        assertEquals(Verdict.WRONG_ANSWER, Judge.verdictOf(run(0, "4\n", "", false, false, false), "3\n"));
        assertEquals(Verdict.RUNTIME_ERROR, Judge.verdictOf(run(1, "", "ZeroDivisionError", false, false, false), "3\n"));
        assertEquals(Verdict.MEMORY_LIMIT, Judge.verdictOf(run(137, "", "", false, true, false), "3\n"));
        assertEquals(Verdict.MEMORY_LIMIT, Judge.verdictOf(run(1, "", "MemoryError", false, false, false), "3\n"));
        assertEquals(Verdict.OUTPUT_LIMIT, Judge.verdictOf(run(1, "xxx", "", false, false, true), "3\n"));
    }

    @Test
    void timeLimitWinsOverEverythingElse() {
        assertEquals(Verdict.TIME_LIMIT, Judge.verdictOf(run(-1, "3\n", "", true, true, true), "3\n"));
    }
}
