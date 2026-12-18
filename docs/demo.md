# Demo: Technologie-Setup (Walking Skeleton)

Stand des Branches `demo/judge+course` (baut auf `demo/submission+result` auf).
Zeigt den kompletten Weg einer Abgabe durch alle Services mit echter Docker-Sandbox.

```
Browser (React, :5173)
  │  POST /submissions (Datei)                         GET /results/{id}/stream (SSE)
  ▼                                                     ▲
submission-service :8082 ──► MinIO "submissions"        │
  │  submission.created                          results-service :8083 ──► results_db
  ▼                                                     ▲  result.judged
RabbitMQ  studgrade.submissions ──► judge.jobs ──► judge-worker :8084 (n×) ──► studgrade.results
                                       │  (nach 3 Fehlversuchen)   │
                                       ▼                           ├─ lädt Code + Testfälle aus MinIO
                                  judge.jobs.dlq                   └─ startet je Testfall einen Docker-Container
course-service :8081 ──► course_db + MinIO "testcases" (Testfälle + assignment.json mit Limits)
```

## Voraussetzungen

- Docker Desktop läuft
- Java 21, Node.js (für das Frontend)

## Starten

Jeder Befehl in einem eigenen Terminal, im Repo-Wurzelverzeichnis:

```bash
docker compose up -d
```

```bash
cd services/course-service && ./mvnw spring-boot:run
```

```bash
cd services/submission-service && ./mvnw spring-boot:run
```

```bash
cd services/results-service && ./mvnw spring-boot:run
```

```bash
cd services/judge-worker && ./mvnw spring-boot:run
```

```bash
cd frontend && npm install && npm run dev
```

Dann http://localhost:5173 öffnen. Der course-service legt beim ersten Start die Demo-Aufgabe
„Summe zweier Zahlen“ mit drei Testfällen an (einer davon versteckt).

| Oberfläche | URL | Login |
|---|---|---|
| Frontend | http://localhost:5173 | – |
| RabbitMQ Management | http://localhost:15672 | studgrade / studgrade |
| MinIO Console | http://localhost:9001 | studgrade / studgrade123 |

## Was man in der Demo zeigen kann

| Technologie | Was zeigen | Wo sieht man es |
|---|---|---|
| REST + MinIO | Abgabe hochladen, Antwort sofort (202 + Job-ID) | Frontend „Bestätigung nach … ms“, MinIO-Bucket `submissions` |
| RabbitMQ | Job wandert über Exchange in `judge.jobs`, Ergebnis über `studgrade.results` | RabbitMQ UI → Queues |
| Docker-Sandbox | Beispiel-Buttons: Endlosschleife → Zeitlimit, Speicher → Speicherlimit, Netzwerk → Laufzeitfehler, Fork-Bomb → Zeitlimit (Prozesslimit greift), riesige Ausgabe → Ausgabelimit | Frontend-Ergebnistabelle |
| PostgreSQL (DB per Service) | `course_db`, `submission_db`, `results_db` | z. B. `docker compose exec postgres psql -U studgrade results_db -c 'select * from results'` |
| SSE (Live-Update) | Ergebnis erscheint ohne Neuladen | Frontend, Browser-DevTools → Network → `stream` |
| Horizontale Skalierung | zweiten Worker starten, mehrere Abgaben schicken: beide holen Jobs aus derselben Queue | Spalte „Worker“ in der Lehrenden-Ansicht |
| Ausfallsicherheit (QS-04) | Worker während eines Jobs hart beenden (`kill -9`): Job geht zurück in die Queue und wird vom anderen Worker bewertet | Worker-Logs, RabbitMQ UI |
| Idempotenz | doppeltes Ergebnis wird ignoriert | Log „Duplicate result … ignored“ im results-service |

Zweiten Worker starten:

```bash
cd services/judge-worker && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8085
```

## API ohne Frontend

```bash
curl -s localhost:8081/assignments
```

```bash
printf 'a, b = map(int, input().split())\nprint(a + b)\n' > /tmp/main.py && curl -s -F assignmentId=00000000-0000-0000-0000-000000000001 -F studentId=s-0001 -F file=@/tmp/main.py localhost:8082/submissions
```

```bash
curl -s localhost:8083/results/<submissionId>
```

## Sandbox-Einstellungen je Container

Kein Netzwerk (`--network none`), Speicherlimit ohne Swap (aus der Aufgabe), 1 CPU, max. 64 Prozesse,
alle Linux-Capabilities entfernt, `no-new-privileges`, Benutzer `nobody`, Log-Größe 1 MB,
stdout wird nach 64 KB abgeschnitten. Der Container wird nach jedem Lauf gelöscht.
Der Worker spricht von außen mit dem Docker-Daemon; der Docker-Socket wird nie in einen
Sandbox-Container gemountet. Gestartete Sandbox-Container tragen das Label `studgrade=sandbox`
(`docker ps -a --filter label=studgrade=sandbox` sollte nach jedem Lauf leer sein, QS-03).

## Erste Messwerte (18.12.2026, MacBook Air, Docker Desktop, Demo-Aufgabe mit 3 Testfällen)

Grobe Einzelmessungen aus dem End-to-End-Test, noch keine k6-Lasttests. Sie zeigen aber schon, wo die Trade-offs liegen.

| Fall | Ergebnis | Zeit |
|---|---|---|
| Bestätigung POST /submissions | 202 + Job-ID | 15–90 ms (QS-06 Ziel: p95 < 500 ms) |
| Richtige Lösung, Ergebnis im Browser | ACCEPTED 3/3 | 0,5–0,9 s (QS-06 Ziel: p95 < 10 s) |
| Python-Laufzeit je Testfall im Container | | 45–80 ms; Container anlegen + starten + löschen kostet zusätzlich ca. 100 ms je Testfall |
| Syntaxfehler | COMPILE_ERROR | 0,3 s |
| Endlosschleife | TIME_LIMIT | 3 s je Testfall (Limit 2 s + 1 s Toleranz für Containerstart, QS-03 Ziel ≤ Limit + 1 s) |
| Speicher fressen | MEMORY_LIMIT (OOM-Kill) | < 0,1 s je Testfall |
| Netzwerkzugriff | RUNTIME_ERROR (DNS schlägt fehl) | 1,3 s je Testfall |
| Datei in /sandbox schreiben | RUNTIME_ERROR (Permission denied) | < 0,1 s |
| Fork-Bomb | TIME_LIMIT, `BlockingIOError` durch Prozesslimit | 3 s je Testfall; das Beenden des Containers dauert danach aber noch 10–25 s |
| Worker mit `kill -9` mitten im Job beendet | Job wird vom zweiten Worker bewertet, genau 1 Ergebnis | ca. 13 s statt 10 s (QS-04) |

Gefundene Probleme und ihre Lösung im Code:
- **Langsames Beenden bei Fork-Bomb:** Der Docker-API-Aufruf `kill` hing bis zu 25 s und lief dann in einen Fehler. Dadurch wurde der Job wiederholt und landete schließlich in der DLQ, obwohl der Fehler beim Studierenden-Code lag. Jetzt wird asynchron beendet und gelöscht; das Verdict steht sofort fest.
- **Netzwerkzugriff endete als Zeitlimit:** Ohne Netzwerk wartet der musl-Resolver (Alpine) 2 × 5 s auf DNS. Die Sandbox setzt jetzt `--dns 127.0.0.1` mit `timeout:1 attempts:1`. Wichtig: Mit `NetworkDisabled=true` ignoriert Docker die DNS-Optionen, `--network none` allein reicht.
- **Verwaiste Container nach `kill -9` eines Workers:** Jeder Worker entfernt alle 30 s Sandbox-Container, die älter als 60 s sind.

## Bekannte Einschränkungen (bewusst, für später)

- **MinIO-Image:** `minio/minio` gibt es auf Docker Hub nicht mehr. Verwendet wird der Community-Build
  `pgsty/minio`. Da die Services nur die S3-API nutzen, ist ein Wechsel (RustFS, SeaweedFS, Garage) möglich.
  Das ist ein Kandidat für ein ADR.
- **Kein Outbox-Pattern:** Datei speichern, DB-Eintrag und Nachricht senden sind nicht atomar.
- **Zeitmessung:** Wanduhrzeit des Containers (Start bis Ende, laut Docker), noch keine CPU-Zeit (QS-09).
- **Nachlaufende Container:** Ein abgebrochener Container (z. B. Fork-Bomb) kann noch Sekunden CPU/Speicher belegen, während der Worker schon den nächsten Testfall misst. Das ist für die Fairness (QS-09) zu beachten.
- **Ein Container pro Testfall:** sauber isoliert, kostet aber Startzeit; genau das soll der Vergleich mit WebAssembly messen.
- **Docker Desktop ist nicht rootless:** Container laufen in der Linux-VM von Docker Desktop. Rootless Docker erst auf Linux/k3s.
- **SSE nur pro Instanz:** Mit mehreren results-service-Instanzen bräuchte es Redis Pub/Sub o. Ä.
- **Noch nicht enthalten:** Keycloak, Kurse/Einschreibung, Prometheus/Grafana, Micro-Frontends, Services als Container in Compose.
