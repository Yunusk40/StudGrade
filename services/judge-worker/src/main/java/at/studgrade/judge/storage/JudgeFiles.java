package at.studgrade.judge.storage;

import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Loads code and test cases from MinIO. Layout of the testcases bucket: see course-service TestCaseStorage. */
@Component
public class JudgeFiles {

    /** Content of testcases/&lt;assignmentId&gt;/assignment.json, written by the course-service. */
    public record AssignmentConfig(int timeLimitMs, int memoryLimitMb, Set<String> hiddenTestCases) {
    }

    public record TestCaseFiles(String name, byte[] input, String expectedOutput) {
    }

    private final MinioClient minio;
    private final MinioProperties props;
    private final JsonMapper json;

    public JudgeFiles(MinioProperties props, JsonMapper json) {
        this.props = props;
        this.json = json;
        this.minio = MinioClient.builder()
                .endpoint(props.endpoint())
                .credentials(props.accessKey(), props.secretKey())
                .build();
    }

    public byte[] code(String objectKey) {
        return read(props.submissionsBucket(), objectKey);
    }

    public AssignmentConfig config(String assignmentId) {
        return json.readValue(read(props.testcasesBucket(), assignmentId + "/assignment.json"), AssignmentConfig.class);
    }

    /** All "&lt;name&gt;.in" / "&lt;name&gt;.out" pairs of the assignment, sorted by name. */
    public List<TestCaseFiles> testCases(String assignmentId) {
        Set<String> names = new TreeSet<>();
        try {
            for (Result<Item> r : minio.listObjects(ListObjectsArgs.builder()
                    .bucket(props.testcasesBucket()).prefix(assignmentId + "/").build())) {
                String key = r.get().objectName();
                if (key.endsWith(".in")) {
                    names.add(key.substring(assignmentId.length() + 1, key.length() - 3));
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not list test cases of " + assignmentId, e);
        }
        List<TestCaseFiles> result = new ArrayList<>();
        for (String name : names) {
            String prefix = props.testcasesBucket();
            result.add(new TestCaseFiles(name,
                    read(prefix, assignmentId + "/" + name + ".in"),
                    new String(read(prefix, assignmentId + "/" + name + ".out"), java.nio.charset.StandardCharsets.UTF_8)));
        }
        return result;
    }

    private byte[] read(String bucket, String key) {
        try (var in = minio.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
            return in.readAllBytes();
        } catch (Exception e) {
            throw new IllegalStateException("Could not read " + bucket + "/" + key + " from MinIO", e);
        }
    }
}
