package at.studgrade.course.storage;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Layout in bucket "testcases" (read by the judge-worker):
 * <pre>
 *   &lt;assignmentId&gt;/assignment.json   limits: {"timeLimitMs":..., "memoryLimitMb":...}
 *   &lt;assignmentId&gt;/01.in, 01.out       one pair per test case
 * </pre>
 */
@Component
public class TestCaseStorage {

    private final MinioClient minio;
    private final String bucket;

    public TestCaseStorage(MinioClient minio, MinioProperties props) {
        this.minio = minio;
        this.bucket = props.bucket();
    }

    public void ensureBucket() throws Exception {
        if (!minio.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            minio.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
    }

    public void putText(UUID assignmentId, String fileName, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        try {
            minio.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(assignmentId + "/" + fileName)
                    .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                    .contentType("text/plain")
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Could not store " + fileName + " in MinIO", e);
        }
    }

    public String getText(UUID assignmentId, String fileName) {
        try (var in = minio.getObject(GetObjectArgs.builder().bucket(bucket).object(assignmentId + "/" + fileName).build())) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Could not read " + fileName + " from MinIO", e);
        }
    }
}
