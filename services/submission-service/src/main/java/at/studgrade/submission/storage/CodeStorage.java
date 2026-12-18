package at.studgrade.submission.storage;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.UUID;

/** Stores the uploaded source code in MinIO (bucket "submissions"), not in the database. */
@Component
public class CodeStorage {

    private final MinioClient minio;
    private final String bucket;

    public CodeStorage(MinioClient minio, MinioProperties props) {
        this.minio = minio;
        this.bucket = props.bucket();
    }

    /** Creates the bucket on startup if it does not exist yet. */
    @EventListener(ApplicationReadyEvent.class)
    void ensureBucket() throws Exception {
        if (!minio.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            minio.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
    }

    /** @return the object key, e.g. "3f2a.../main.py" */
    public String store(UUID submissionId, byte[] code) {
        String key = submissionId + "/main.py";
        try {
            minio.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(key)
                    .stream(new ByteArrayInputStream(code), code.length, -1)
                    .contentType("text/x-python")
                    .build());
            return key;
        } catch (Exception e) {
            throw new IllegalStateException("Could not store code in MinIO", e);
        }
    }
}
