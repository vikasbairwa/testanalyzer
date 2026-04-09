# Test Execution Analyzer (Java 25)

Production-grade test analytics platform that ingests JUnit and JaCoCo XML, computes quality signals (coverage + stability), and serves both a reusable parsing library and a scalable Spring Boot service.

## Java 25 Stack

- Java 25 with preview features (`--enable-preview`)
- Records for API and domain transfer models
- Pattern matching `switch` for XML and gate/result branching
- Structured concurrency (`StructuredTaskScope` + `Joiner.awaitAllSuccessfulOrThrow()`) for coordinated upload processing
- Stream Gatherers for trend windows
- Virtual threads in Spring MVC (`spring.threads.virtual.enabled=true`)

## Architectural Diagram

```mermaid
flowchart LR
    subgraph Producer
        A[CLI / CI / curl] --> B[POST /api/reports/upload]
    end

    subgraph test-viz-app
        B --> C[ReportProcessingService]
        C --> D[ReportParserService from test-viz-core]
        C --> E[(PostgreSQL)]
        C --> F[TrendAnalysisService PSS preview]
        C --> G[AlertingService]
        G --> H[(Redis Pub/Sub)]
        H --> I[NotificationBroadcaster]
        I --> J[SSE /api/notifications/stream]
    end

    subgraph Frontend
        J --> K[Dashboard Toasts]
        L[GET latest/trends/flaky/master-coverage/check-gate] --> K
    end

    subgraph test-viz-core
        M[CLI Main] --> D
        M --> N[Gate check call]
    end
```

## Dashboard Screenshot

Add your dashboard screenshot file at `docs/images/dashboard.png`, then it will render directly in GitHub:

![TestViz Dashboard](docs/images/dashboard.png)

## Dual-Use Design: Library vs Service

- `test-viz-core` (library/CLI)
  - Parses XML securely (XXE hardened)
  - Can run standalone in local scripts or CI
  - Supports gatekeeper flags (`--min-pss`, `--min-coverage`, `--api-key`)
- `test-viz-app` (service)
  - Persists runs, computes trends/flaky/PSS, serves dashboard APIs
  - Streams Redis-backed alerts to browsers over SSE
  - Enforces API key security + Redis rate limiting

This split keeps parsing logic reusable while centralizing analytics and observability in the service.

## Key Metrics

### PSS (Project Stability Score)

- Input window: recent run history, normalized PASS/FAIL transitions per test
- Formula (implemented): `PSS = 1 - (flips / (n - 1))`
- Interpretation:
  - `< 0.60` => high risk / unstable
  - `0.60 - 0.84` => medium stability
  - `>= 0.85` => stable

### Coverage Signals

- Per-run LINE coverage from uploaded JaCoCo counters
- Master coverage from JaCoCo aggregate report (`report-aggregate`)

## Structured Concurrency (Day 12)

Upload processing in `ReportProcessingService` uses `StructuredTaskScope.open(...)` with `Joiner.awaitAllSuccessfulOrThrow()` to coordinate:

1. PSS preview calculation
2. Database persistence
3. Redis alert publishing

Failure behavior: if persistence fails, the scope shuts down and alert publication is not executed.

## Stress Test Folder

The `stress-test/` folder contains scripts and sample XML payloads for load and stability testing:

- `sample_jacoco.xml`: small valid JaCoCo report used as baseline input.
- `bloat_xml.py`: expands a JaCoCo XML by repeating package/class structures to generate large payloads.
- `stress_test.sh`: runs concurrent uploads against `POST /api/reports/upload`.
- `seed_flaky_data.sh`: uploads pass/fail JUnit sequences to simulate flaky-test history for PSS.
- `junit_pass.xml` and `junit_fail.xml`: helper inputs used by flaky-seed and gate scenarios.

### Command to stress test with `sample_jacoco.xml`

Run this from project root:

```bash
bash stress-test/stress_test.sh stress-test/sample_jacoco.xml
```

Optional custom concurrency (example: 10 concurrent requests):

```bash
bash stress-test/stress_test.sh stress-test/sample_jacoco.xml 10
```

If API key auth is enabled, set it before running:

```bash
export TESTVIZ_API_KEY=dev-secret-123
```

## Run Locally

```bash
./mvnw clean install
docker compose up --build
```

Dashboard: [http://localhost:8080](http://localhost:8080)

## Production Compose

Use the production-focused stack:

```bash
docker compose -f docker-compose.prod.yml up --build -d
```

This profile is optimized for long-running workloads (restart policies, persisted Postgres/Redis volumes, tuned JVM options, and service health checks).

## Packaging Output

- Core library artifact: `test-viz-core/target/test-viz-core-0.0.1-SNAPSHOT.jar`
- App artifact: `test-viz-app/target/test-viz-app-0.0.1-SNAPSHOT.jar`
- Docker runtime image: `test-viz-app:latest` (via `Dockerfile` / compose build)

## Maven Central Deployment (test-viz-core)

The `test-viz-core` module is configured for Central publication with:

- source JAR (`maven-source-plugin`)
- javadoc JAR with Java 25 preview support (`maven-javadoc-plugin`)
- GPG signing at `verify` (`maven-gpg-plugin`)
- Sonatype Central publishing (`central-publishing-maven-plugin`) using server id `central`

### Clean Release Checklist

1. **Preflight**
   - Confirm you are on the correct branch and working tree is clean.
   - Ensure `~/.m2/settings.xml` contains Central token under server id `central`.
   - Ensure GPG is available and unlocked (`gpg --list-secret-keys`).

2. **Set release version at root (non-SNAPSHOT)**

```bash
./mvnw versions:set -DnewVersion=0.0.1 -DgenerateBackupPoms=false
```

3. **Build, sign, and publish `test-viz-core`**

```bash
./mvnw -pl test-viz-core -P release clean verify central-publishing:publish
```

4. **Verify publication**
   - Check deployment result in Sonatype Central Portal.
   - Confirm package appears as `io.github.vikasbairwa:test-viz-core:<version>`.

5. **Return to development version**

```bash
./mvnw versions:set -DnewVersion=0.0.2-SNAPSHOT -DgenerateBackupPoms=false
```

Use a non-`SNAPSHOT` version for Central publication.

## Future Roadmap

- AI-assisted anomaly detection for flaky tests and trend outliers
- AI-powered recruitment vetting integration:
  - compare candidate project test hygiene over time
  - evaluate stability/coverage deltas as engineering quality signals
- Multi-team tenancy with per-team rate policies and scoped dashboards
- OpenTelemetry traces for full ingest-to-alert pipeline visibility
