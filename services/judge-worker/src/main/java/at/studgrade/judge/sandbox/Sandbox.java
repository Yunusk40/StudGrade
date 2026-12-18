package at.studgrade.judge.sandbox;

/**
 * Runs untrusted code in isolation. The judge only knows this interface, so the Docker
 * implementation can later be swapped for WebAssembly/Wasmtime (QS-11, planned experiment).
 */
public interface Sandbox {

    ExecutionResult run(ExecutionRequest request);
}
