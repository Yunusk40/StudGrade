package at.studgrade.judge.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "studgrade.minio")
public record MinioProperties(String endpoint, String accessKey, String secretKey,
                              String submissionsBucket, String testcasesBucket) {
}
