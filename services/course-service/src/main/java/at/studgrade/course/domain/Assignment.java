package at.studgrade.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** FA-03: a programming assignment with limits. The test case files themselves lie in MinIO. */
@Entity
@Table(name = "assignments")
public class Assignment {

    @Id
    private UUID id;
    private String title;
    @Column(columnDefinition = "text")
    private String description;
    private String language;
    private int timeLimitMs;
    private int memoryLimitMb;
    private Instant createdAt;

    protected Assignment() {
        // for JPA
    }

    public Assignment(UUID id, String title, String description, int timeLimitMs, int memoryLimitMb) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.language = "python"; // MVP: Python only
        this.timeLimitMs = timeLimitMs;
        this.memoryLimitMb = memoryLimitMb;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLanguage() { return language; }
    public int getTimeLimitMs() { return timeLimitMs; }
    public int getMemoryLimitMb() { return memoryLimitMb; }
    public Instant getCreatedAt() { return createdAt; }
}
