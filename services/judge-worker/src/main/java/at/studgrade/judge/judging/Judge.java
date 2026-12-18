package at.studgrade.judge.judging;

import at.studgrade.judge.messaging.JudgeResultEvent;
import at.studgrade.judge.messaging.JudgeResultEvent.TestCaseResult;
import at.studgrade.judge.messaging.SubmissionCreatedEvent;
import at.studgrade.judge.sandbox.ExecutionRequest;
import at.studgrade.judge.sandbox.ExecutionResult;
import at.studgrade.judge.sandbox.Sandbox;
import at.studgrade.judge.storage.JudgeFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Runs one submission against all test cases of its assignment and determines the verdicts (FA-06, FA-07). */
@Component
public class Judge {

    private static final Logger log = LoggerFactory.getLogger(Judge.class);
    private static final int MAX_OUTPUT_BYTES = 64 * 1024;
    private static final int MAX_SHOWN_OUTPUT_CHARS = 2000;
    /** Syntax check only (no bytecode is written, the working directory is read-only for nobody). */
    private static final List<String> COMPILE_CHECK =
            List.of("python3", "-c", "import sys; compile(open('main.py').read(), 'main.py', 'exec')");
    /** stdin from input.txt; stdout cut by head, pipefail keeps the exit code of python. */
    private static final List<String> RUN = List.of("sh", "-c",
            "set -o pipefail; python3 main.py < input.txt | head -c " + (MAX_OUTPUT_BYTES + 1));

    private final Sandbox sandbox;
    private final JudgeFiles files;
    /** e.g. "worker-8084": shows in the results which worker instance judged a submission. */
    private final String workerId;

    public Judge(Sandbox sandbox, JudgeFiles files, @Value("${server.port}") int port) {
        this.sandbox = sandbox;
        this.files = files;
        this.workerId = "worker-" + port;
    }

    public JudgeResultEvent judge(SubmissionCreatedEvent job) {
        if (!"python".equals(job.language())) {
            throw new IllegalArgumentException("unsupported language " + job.language()); // goes to the DLQ
        }
        byte[] code = files.code(job.codeObjectKey());
        JudgeFiles.AssignmentConfig config = files.config(job.assignmentId());
        List<JudgeFiles.TestCaseFiles> testCases = files.testCases(job.assignmentId());

        // 1) Syntax check -> COMPILE_ERROR for all test cases
        ExecutionResult compile = sandbox.run(new ExecutionRequest(
                Map.of("main.py", code), COMPILE_CHECK, 5000, 128, MAX_OUTPUT_BYTES));
        if (compile.exitCode() != 0) {
            List<TestCaseResult> results = testCases.stream()
                    .map(tc -> new TestCaseResult(tc.name(), Verdict.COMPILE_ERROR.name(), 0,
                            config.hiddenTestCases().contains(tc.name()), null, null, null))
                    .toList();
            return result(job, Verdict.COMPILE_ERROR, results, lastLines(compile.stderr()));
        }

        // 2) One sandbox run per test case
        List<TestCaseResult> results = new ArrayList<>();
        for (JudgeFiles.TestCaseFiles tc : testCases) {
            ExecutionResult run = sandbox.run(new ExecutionRequest(
                    Map.of("main.py", code, "input.txt", tc.input()), RUN,
                    config.timeLimitMs(), config.memoryLimitMb(), MAX_OUTPUT_BYTES));
            Verdict verdict = verdictOf(run, tc.expectedOutput());
            boolean hidden = config.hiddenTestCases().contains(tc.name());
            // FA-11/FA-12: hidden test cases never reveal input or output
            results.add(new TestCaseResult(tc.name(), verdict.name(), run.durationMs(), hidden,
                    hidden ? null : shorten(tc.expectedOutput()),
                    hidden ? null : shorten(run.stdout()),
                    hidden ? null : lastLines(run.stderr())));
            log.info("submission {} test {}: {} ({} ms)", job.submissionId(), tc.name(), verdict, run.durationMs());
        }
        Verdict overall = results.stream()
                .map(r -> Verdict.valueOf(r.verdict()))
                .filter(v -> v != Verdict.ACCEPTED)
                .findFirst()
                .orElse(Verdict.ACCEPTED);
        return result(job, overall, results, null);
    }

    static Verdict verdictOf(ExecutionResult run, String expected) {
        if (run.timedOut()) return Verdict.TIME_LIMIT;
        if (run.oomKilled() || run.stderr().contains("MemoryError")) return Verdict.MEMORY_LIMIT;
        if (run.outputTooLarge()) return Verdict.OUTPUT_LIMIT;
        if (run.exitCode() != 0) return Verdict.RUNTIME_ERROR;
        return OutputComparator.matches(expected, run.stdout()) ? Verdict.ACCEPTED : Verdict.WRONG_ANSWER;
    }

    private JudgeResultEvent result(SubmissionCreatedEvent job, Verdict verdict, List<TestCaseResult> results,
                                    String compileOutput) {
        int passed = (int) results.stream().filter(r -> Verdict.ACCEPTED.name().equals(r.verdict())).count();
        return new JudgeResultEvent(job.submissionId(), job.assignmentId(), job.studentId(), verdict.name(),
                passed, results.size(), results, compileOutput, workerId, Instant.now());
    }

    private static String shorten(String s) {
        return s == null || s.length() <= MAX_SHOWN_OUTPUT_CHARS ? s : s.substring(0, MAX_SHOWN_OUTPUT_CHARS) + "\n...";
    }

    /** Python tracebacks: the last lines contain the actual error. */
    private static String lastLines(String s) {
        if (s == null || s.isBlank()) return null;
        String[] lines = s.strip().split("\n");
        return String.join("\n", List.of(lines).subList(Math.max(0, lines.length - 6), lines.length));
    }
}
