package at.studgrade.judge.sandbox;

/**
 * @param exitCode       exit code of the process (-1 if it was killed because of the time limit)
 * @param stdout         standard output (at most maxOutputBytes + 1 bytes)
 * @param stderr         standard error (shortened)
 * @param durationMs     run time measured by Docker (start to exit), without container setup
 * @param timedOut       time limit exceeded
 * @param oomKilled      killed by the kernel because of the memory limit
 * @param outputTooLarge stdout was longer than maxOutputBytes
 */
public record ExecutionResult(int exitCode, String stdout, String stderr, long durationMs,
                              boolean timedOut, boolean oomKilled, boolean outputTooLarge) {
}
