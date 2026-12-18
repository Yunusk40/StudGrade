package at.studgrade.results.api;

import at.studgrade.results.domain.Result;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * FA-08: live result via Server-Sent Events. The browser keeps one HTTP connection open per submission
 * and receives the result as soon as the judge-worker's message arrived.
 * Note: the emitters live in memory; with several results-service instances a browser only gets the
 * result if the message is processed by "its" instance (later: Redis pub/sub or sticky routing).
 */
@Component
public class ResultStream {

    private static final long TIMEOUT_MS = 120_000;

    private final Map<UUID, List<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final JsonMapper json;

    public ResultStream(JsonMapper json) {
        this.json = json;
    }

    public SseEmitter subscribe(UUID submissionId, Result current) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        if (current != null && current.isJudged()) {
            send(emitter, current);           // already done: answer at once
            emitter.complete();
            return emitter;
        }
        emitters.computeIfAbsent(submissionId, id -> new CopyOnWriteArrayList<>()).add(emitter);
        Runnable remove = () -> emitters.getOrDefault(submissionId, List.of()).remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        if (current != null) {
            send(emitter, current);           // PENDING
        }
        return emitter;
    }

    public void publish(Result result) {
        List<SseEmitter> list = emitters.remove(result.getSubmissionId());
        if (list == null) return;
        for (SseEmitter emitter : list) {
            send(emitter, result);
            emitter.complete();
        }
    }

    private void send(SseEmitter emitter, Result result) {
        try {
            emitter.send(SseEmitter.event().name("result").data(ResultView.of(result, json)));
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
    }
}
