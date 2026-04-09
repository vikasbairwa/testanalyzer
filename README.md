# TestAnalyzer

A Java 25 project that takes raw test reports and turns them into something actually useful: live quality metrics, trend tracking, and automated gate checks.

I built this end to end: backend architecture, real-time analytics pipeline, CI/CD integration, API security, containerized deployment, and a standalone library published to Maven Central. The goal was to build something production-minded, not just a demo.

## What I Built

### TestViz Platform (`test-execution-analyzer/`)

- Parses JUnit and JaCoCo XML reports from CI pipelines.
- Computes coverage trends and a Project Stability Score (PSS) to catch flaky tests early.
- Streams real-time risk alerts to the dashboard over SSE, backed by Redis for low-latency notifications.
- Exposes REST APIs with API-key authentication, rate limiting, and an observability-ready design.

### Two ways to use it

- Reusable Java library + CLI for report parsing and quality gate enforcement (drop into any CI pipeline).
- Spring Boot service with a dashboard for team-wide visibility into test health over time.

## Maven Central

The core library is published as `io.github.vikasbairwa:test-viz-core`.  
The release pipeline includes GPG signing, sources/Javadocs, and a Central publishing profile.

- Artifact page: [Maven Central - test-viz-core](https://central.sonatype.com/artifact/io.github.vikasbairwa/test-viz-core)

```xml
<dependency>
    <groupId>io.github.vikasbairwa</groupId>
    <artifactId>test-viz-core</artifactId>
    <version>0.0.1</version>
</dependency>
```
## Tech Stack

- **Java 25**: records, pattern matching, stream gatherers, structured concurrency, virtual threads
- **Spring Boot 4**: REST APIs, security filters, persistence layer, observability hooks
- **PostgreSQL + Redis**: durable analytics storage and low-latency pub/sub alerts
- **Docker Compose**: consistent local and production-like environments
- **Maven multi-module**: clean separation between core library, Spring Boot app, and UI

## How It Works

1. CI pipelines POST test XML reports to the API after each run.
2. The dashboard shows current coverage, historical trends, flaky-test signals, and gate status.
3. The CLI can fail builds automatically when stability or coverage drops below configured thresholds.
4. Teams can adopt just the parser library or the full platform; both are independently usable.

## Demo

![TestViz Dashboard Demo](test-execution-analyzer/docs/images/dashboard.png)

## What It's Useful For

- Catching quality drift before it reaches production.
- Flagging brittle or unstable tests early using PSS-based signals.
- Blocking risky merges in CI/CD with coverage and stability thresholds as hard gates.
- Giving engineering teams a historical view of test-system health across services.

---

For module-level docs and release commands, see `test-execution-analyzer/README.md`.
