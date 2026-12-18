# StudGrade – Projektkontext

## Projekt
StudGrade ist ein **verteilter Autograder für Programmieraufgaben**: Lehrende legen Aufgaben mit Testfällen an, Studierende laden Code hoch, das System führt ihn in einer isolierten Sandbox gegen die Testfälle aus und bewertet ihn automatisch.

- Kontext: SWA-Projekt, MSc Software Design and Engineering, FH Campus Wien
- Themengruppe 4 (Göschka): *Distributed Architecture – Trade-offs and design decisions*
- Team: Projektgruppe I – Yunus Kara, Marcel Colic
- Architekturentscheidungen müssen begründet und möglichst gemessen werden (Trade-offs).
- Dokumentation nach arc42 (SWAD), liegt unter `docs/`. Anforderungs-IDs: FA-xx (funktional), QZ-xx (Qualitätsziele), QS-xx (Qualitätsszenarien), TR/OR/RR-xx (Randbedingungen).

## Architektur
Microservices, asynchrone Kommunikation über RabbitMQ.

Ablauf einer Abgabe:
1. `submission-service` nimmt Code per REST an, speichert die Datei in MinIO, legt Metadaten in PostgreSQL an (Status QUEUED) und schickt einen Job an RabbitMQ. Antwortet sofort mit Job-ID.
2. `judge-worker` (n Instanzen) holt den Job, lädt Code + Testfälle aus MinIO, führt den Code in einem Docker-Container aus (kein Netzwerk, CPU-/Speicher-/Zeit-/PID-Limits), vergleicht stdout mit erwarteter Ausgabe, bestimmt Verdicts und sendet das Ergebnis an RabbitMQ.
3. `results-service` speichert das Ergebnis (idempotent pro submissionId!) und pusht es per WebSocket/SSE ins Frontend.
4. `course-service` verwaltet Kurse, Aufgaben und Testfälle (Testfall-Dateien in MinIO).

Verdicts: ACCEPTED, WRONG_ANSWER, TIME_LIMIT, MEMORY_LIMIT, RUNTIME_ERROR, COMPILE_ERROR, OUTPUT_LIMIT.
Testmodell im MVP: stdin/stdout-Testfälle (`.in`/`.out`-Paare), normalisierter Ausgabevergleich (Zeilenenden, Leerzeichen am Zeilenende, Leerzeilen am Ende ignorieren).

Wichtig:
- Redelivery bedeutet, dass ein Job mehrfach laufen kann → Ergebnisspeicherung muss idempotent sein.
- Dead-Letter-Queue für wiederholt fehlschlagende Jobs.
- Nie den Docker-Socket in einen Container mounten, der fremden Code ausführt.
- Sandbox-Aufrufe im Worker hinter einem Interface kapseln (später Vergleich Docker vs. WebAssembly/Wasmtime).

## Tech Stack
| Bereich | Technologie |
|---|---|
| Backend-Services | Java 21, Spring Boot (Maven), Package-Basis `at.studgrade` |
| Judge-Worker | Spring Boot (Option: Go), docker-java |
| Messaging | RabbitMQ (Spring AMQP); Kafka später als Vergleich |
| Sandbox | rootless Docker; WebAssembly (Wasmtime) später als Vergleich |
| Datenbank | PostgreSQL, eine Datenbank pro Service (course_db, submission_db, results_db) |
| Dateien | MinIO (Buckets: `submissions`, `testcases`) |
| Rangliste (später) | Redis |
| Frontend | React + Vite, später Shell mit 2 Micro-Frontends (Studierende, Lehrende) |
| Auth (später) | Keycloak (OIDC, JWT), Spring OAuth2 Resource Server |
| Live-Updates | WebSocket/SSE |
| Monitoring/Tests | Prometheus, Grafana, k6 |
| Deployment | Docker Compose (Entwicklung), k3s optional für die Demo |

## Repo-Struktur
```
StudGrade/
├── docker-compose.yml        # RabbitMQ, PostgreSQL, MinIO
├── infra/postgres/init.sql   # legt course_db, submission_db, results_db an
├── services/
│   ├── course-service/       # Port 8081
│   ├── submission-service/   # Port 8082
│   ├── results-service/      # Port 8083
│   └── judge-worker/         # Port 8084
├── frontend/
└── docs/
```

Lokale Zugangsdaten (nur Entwicklung): RabbitMQ `studgrade/studgrade` (5672, UI 15672), PostgreSQL `studgrade/studgrade` (5432), MinIO `studgrade/studgrade123` (API 9000, UI 9001).

## Konventionen
- Dokumentation Deutsch; Code, APIs und Commit-Nachrichten Englisch.
- Konfiguration als `application.yml`.
- Nachrichten zwischen Services als JSON; Job- und Ergebnisformat gemeinsam festlegen, bevor parallel entwickelt wird.

## Stand und nächste Schritte
- [x] Repo angelegt
- [x] docker-compose.yml + init.sql (RabbitMQ, PostgreSQL, MinIO als `pgsty/minio`)
- [x] Vier Spring-Boot-Module unter `services/`
- [x] application.yaml je Service (Ports, PostgreSQL, RabbitMQ, MinIO)
- [x] Walking Skeleton: POST /submissions → MinIO + Job in RabbitMQ → Worker → results-service speichert (Branch `demo/judge+course`, Anleitung `docs/demo.md`)
- [x] Echte Sandbox-Ausführung (Python) im judge-worker
- [ ] course-service: Aufgaben + Testfälle fertig, Kurse/Einschreibung fehlen
- [ ] Frontend: Demo-Seite (React + Vite, SSE) vorhanden, Micro-Frontends fehlen
- [ ] Keycloak

MVP = FA-01 bis FA-07: nur Python, stdin/stdout-Tests, Docker-Sandbox.

## Arbeitsweise mit Claude
Der Entwickler lernt die Technologien (RabbitMQ, Docker-Sandbox, Keycloak, k3s) gerade erst kennen: Änderungen bitte kurz erklären und in kleinen, nachvollziehbaren Schritten vorgehen.
