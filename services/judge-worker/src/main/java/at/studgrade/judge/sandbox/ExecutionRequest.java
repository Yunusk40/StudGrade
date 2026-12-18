package at.studgrade.judge.sandbox;

import java.util.List;
import java.util.Map;

/**
 * @param files          files placed in the working directory, e.g. "main.py" and "input.txt"
 * @param command        command run inside the working directory
 * @param timeLimitMs    wall-clock limit of the run
 * @param memoryLimitMb  memory limit (no swap)
 * @param maxOutputBytes stdout is cut after this many bytes
 */
public record ExecutionRequest(Map<String, byte[]> files, List<String> command,
                               int timeLimitMs, int memoryLimitMb, int maxOutputBytes) {
}
