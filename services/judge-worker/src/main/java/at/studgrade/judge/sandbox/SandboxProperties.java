package at.studgrade.judge.sandbox;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param dockerHost  e.g. unix:///var/run/docker.sock; empty = DOCKER_HOST or the Docker Desktop socket
 * @param pythonImage image used for Python submissions
 * @param cpus        CPU share per run (1.0 = one core)
 * @param pidsLimit   max. number of processes (protects against fork bombs, QS-02)
 */
@ConfigurationProperties(prefix = "studgrade.sandbox")
public record SandboxProperties(String dockerHost, String pythonImage, double cpus, long pidsLimit) {
}
