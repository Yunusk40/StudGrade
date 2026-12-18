package at.studgrade.judge.sandbox;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.InspectContainerResponse;
import com.github.dockerjava.api.command.WaitContainerResultCallback;
import com.github.dockerjava.api.exception.DockerClientException;
import com.github.dockerjava.api.exception.NotFoundException;
import com.github.dockerjava.api.model.Capability;
import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.LogConfig;
import com.github.dockerjava.api.model.StreamType;
import com.github.dockerjava.core.DefaultDockerClientConfig;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * One short-lived container per run, created through the Docker API (docker-java).
 * The worker talks to the Docker daemon from the host; the socket is never mounted into the sandbox.
 *
 * <p>Isolation of every container:
 * no network, memory limit without swap, 1 CPU, process limit, all Linux capabilities dropped,
 * no-new-privileges, non-root user (nobody), limited log size. The container is always removed.
 */
@Component
public class DockerSandbox implements Sandbox {

    private static final Logger log = LoggerFactory.getLogger(DockerSandbox.class);
    private static final String WORKDIR = "/sandbox";
    private static final int MAX_STDERR_CHARS = 4000;
    /** Extra wall-clock time for container start/stop before we kill it; the verdict uses Docker's own timing. */
    private static final int KILL_GRACE_MS = 1000;

    private final DockerClient docker;
    private final SandboxProperties props;
    private final ScheduledExecutorService cleanup = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("sandbox-cleanup").daemon().factory());

    public DockerSandbox(SandboxProperties props) {
        this.props = props;
        String host = resolveDockerHost(props.dockerHost());
        var config = DefaultDockerClientConfig.createDefaultConfigBuilder().withDockerHost(host).build();
        var http = new ApacheDockerHttpClient.Builder()
                .dockerHost(config.getDockerHost())
                .sslConfig(config.getSSLConfig())
                .maxConnections(20)
                .connectionTimeout(Duration.ofSeconds(10))
                .responseTimeout(Duration.ofSeconds(60))
                .build();
        this.docker = DockerClientImpl.getInstance(config, http);
        log.info("Docker sandbox uses {}", host);
    }

    /** Pulls the Python image once at startup, so the first submission is not slowed down. */
    @EventListener(ApplicationReadyEvent.class)
    void pullImageIfMissing() throws InterruptedException {
        try {
            docker.inspectImageCmd(props.pythonImage()).exec();
        } catch (NotFoundException e) {
            log.info("Pulling sandbox image {} ...", props.pythonImage());
            docker.pullImageCmd(props.pythonImage()).start().awaitCompletion();
        }
    }

    public String pythonImage() {
        return props.pythonImage();
    }

    @Override
    public ExecutionResult run(ExecutionRequest request) {
        long memoryBytes = request.memoryLimitMb() * 1024L * 1024L;
        HostConfig hostConfig = HostConfig.newHostConfig()
                .withNetworkMode("none")                            // QS-01: no network
                .withMemory(memoryBytes)
                .withMemorySwap(memoryBytes)                        // same value = no swap
                .withNanoCPUs((long) (props.cpus() * 1_000_000_000L))
                .withPidsLimit(props.pidsLimit())                   // QS-02: fork bomb
                .withCapDrop(Capability.ALL)
                .withSecurityOpts(List.of("no-new-privileges"))
                // DNS fails within 1 s instead of musl's default 5 s; the host's resolver config is not copied in
                .withDns(List.of("127.0.0.1"))
                .withDnsOptions(List.of("timeout:1", "attempts:1"))
                .withLogConfig(new LogConfig(LogConfig.LoggingType.JSON_FILE, Map.of("max-size", "1m")));

        String containerId = docker.createContainerCmd(props.pythonImage())
                .withHostConfig(hostConfig)
                .withUser("65534:65534")                            // nobody, not root
                .withWorkingDir(WORKDIR)
                .withCmd(request.command())
                .withLabels(Map.of("studgrade", "sandbox"))         // makes leftover containers easy to find
                .exec()
                .getId();
        try {
            docker.copyArchiveToContainerCmd(containerId)
                    .withTarInputStream(tar(request.files()))
                    .withRemotePath("/")
                    .exec();

            docker.startContainerCmd(containerId).exec();
            boolean killed = false;
            try {
                docker.waitContainerCmd(containerId)
                        .exec(new WaitContainerResultCallback())
                        .awaitStatusCode(request.timeLimitMs() + KILL_GRACE_MS, TimeUnit.MILLISECONDS);
            } catch (DockerClientException timeout) {
                killed = true;
                cleanup.execute(() -> kill(containerId));           // QS-03: hard stop, without waiting for it
            }

            InspectContainerResponse.ContainerState state = docker.inspectContainerCmd(containerId).exec().getState();
            long durationMs = duration(state);
            if (killed && durationMs < 0) durationMs = request.timeLimitMs() + KILL_GRACE_MS; // still dying
            boolean timedOut = killed || durationMs > request.timeLimitMs();

            var stdout = new StringBuilder();
            var stderr = new StringBuilder();
            readLogs(containerId, stdout, stderr);

            boolean tooLarge = stdout.toString().getBytes(StandardCharsets.UTF_8).length > request.maxOutputBytes();
            int exitCode = killed || state.getExitCodeLong() == null ? -1 : state.getExitCodeLong().intValue();
            return new ExecutionResult(exitCode, stdout.toString(), shorten(stderr.toString()), durationMs,
                    timedOut, Boolean.TRUE.equals(state.getOOMKilled()), tooLarge);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while running sandbox", e);
        } finally {
            removeLater(containerId, 1);                            // QS-03: no orphaned containers
        }
    }

    /**
     * A kill can take many seconds (measured: about 15 s for a fork bomb on Docker Desktop). The worker does not
     * wait for it and it must not turn into an infrastructure error and a retried job: the verdict is TIME_LIMIT.
     */
    private void kill(String containerId) {
        try {
            docker.killContainerCmd(containerId).exec();
        } catch (Exception e) {
            log.warn("Kill of container {} did not finish in time: {}", containerId, e.getMessage());
        }
    }

    /** Removes the container in the background (retried), so the worker can take the next job immediately. */
    private void removeLater(String containerId, int attempt) {
        cleanup.schedule(() -> {
            try {
                docker.removeContainerCmd(containerId).withForce(true).exec();
            } catch (NotFoundException gone) {
                // already removed
            } catch (Exception e) {
                if (attempt < 20) {
                    removeLater(containerId, attempt + 1);
                } else {
                    log.error("Giving up removing container {}", containerId, e);
                }
            }
        }, attempt == 1 ? 0 : 5, TimeUnit.SECONDS);
    }

    /**
     * Every 30 s: force-removes sandbox containers older than 60 s. No legitimate run takes that long
     * (max. time limit 10 s), so these are leftovers, e.g. of a worker killed with kill -9 while its
     * container was still running (QS-03/QS-04). Safe with several workers on the same Docker host.
     */
    @EventListener(ApplicationReadyEvent.class)
    void startLeftoverSweep() {
        cleanup.scheduleWithFixedDelay(() -> {
            try {
                long cutoff = Instant.now().minusSeconds(60).getEpochSecond();
                docker.listContainersCmd()
                        .withShowAll(true)
                        .withLabelFilter(Map.of("studgrade", "sandbox"))
                        .exec()
                        .stream()
                        .filter(c -> c.getCreated() != null && c.getCreated() < cutoff)
                        .forEach(c -> {
                            log.info("Removing leftover sandbox container {} ({})", c.getId(), c.getStatus());
                            removeLater(c.getId(), 1);
                        });
            } catch (Exception e) {
                log.warn("Leftover sweep failed: {}", e.getMessage());
            }
        }, 0, 30, TimeUnit.SECONDS);
    }

    private void readLogs(String containerId, StringBuilder stdout, StringBuilder stderr) throws InterruptedException {
        docker.logContainerCmd(containerId)
                .withStdOut(true)
                .withStdErr(true)
                .withFollowStream(false)
                .exec(new ResultCallback.Adapter<Frame>() {
                    @Override
                    public void onNext(Frame frame) {
                        String text = new String(frame.getPayload(), StandardCharsets.UTF_8);
                        if (frame.getStreamType() == StreamType.STDERR) {
                            if (stderr.length() < MAX_STDERR_CHARS * 2) stderr.append(text);
                        } else {
                            stdout.append(text);
                        }
                    }
                })
                .awaitCompletion(10, TimeUnit.SECONDS);
    }

    private static long duration(InspectContainerResponse.ContainerState state) {
        try {
            return Duration.between(Instant.parse(state.getStartedAt()), Instant.parse(state.getFinishedAt())).toMillis();
        } catch (Exception e) {
            return -1;
        }
    }

    private static String shorten(String s) {
        return s.length() <= MAX_STDERR_CHARS ? s : s.substring(s.length() - MAX_STDERR_CHARS);
    }

    /** Packs the files into a tar archive under /sandbox (the Docker API only accepts tar for copying). */
    private static ByteArrayInputStream tar(Map<String, byte[]> files) {
        var bytes = new ByteArrayOutputStream();
        try (var tar = new TarArchiveOutputStream(bytes)) {
            var dir = new TarArchiveEntry("sandbox/");
            dir.setMode(0755 | 040000);
            tar.putArchiveEntry(dir);
            tar.closeArchiveEntry();
            for (var file : files.entrySet()) {
                var entry = new TarArchiveEntry("sandbox/" + file.getKey());
                entry.setSize(file.getValue().length);
                entry.setMode(0644);                                // readable for nobody, not writable
                tar.putArchiveEntry(entry);
                tar.write(file.getValue());
                tar.closeArchiveEntry();
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    /** Configured value, else DOCKER_HOST, else the Docker Desktop socket (macOS), else the Linux default. */
    private static String resolveDockerHost(String configured) {
        if (configured != null && !configured.isBlank()) return configured;
        String env = System.getenv("DOCKER_HOST");
        if (env != null && !env.isBlank()) return env;
        Path desktop = Path.of(System.getProperty("user.home"), ".docker", "run", "docker.sock");
        if (Files.exists(desktop)) return "unix://" + desktop;
        return "unix:///var/run/docker.sock";
    }
}
