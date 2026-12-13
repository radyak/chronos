# ADR 0005 — Spring Boot 4 and Java 25

*Status: accepted · 2026-12-13 · Findings: [B-1], [B-2], [B-5]*

## Context

The backends run on Spring Boot 3.5 and Java 17. OSS support for Boot 3.5 ended on 2026-06-30, and Java 17 is two
LTS releases behind.

## Decision

Upgrade to Spring Boot 4 and Java 25 (the latest LTS). It's done right after the test safety net, before the
structural refactorings.

## Consequences

- The refactorings happen on the target platform once, instead of being migrated a second time. The tests from the
  safety net cover the upgrade.
- Jackson 3 (`tools.jackson.*`) replaces Jackson 2 for `ObjectMapper`, custom serializers and exception types. The
  annotation package stays the same, so the shared model's annotations don't change.
- springdoc and Testcontainers move to their Boot 4 lines; this covers [B-2] and [B-5].
- `java.version` is set once in the root POM. Dockerfiles, CI and `CLAUDE.md` move to Java 25.

## Implementation notes

Done with Boot 4.2.0 (OSS support until end of 2027), springdoc 3.3.0 and Testcontainers 2.0.5.

- Boot 4 is modular: starters were renamed (`spring-boot-starter-webmvc`, `*-webmvc-test`, `*-security-test`), and
  Liquibase and the H2 console need their own starter or module, otherwise they are silently not auto-configured.
- Since JDK 23, `javac` doesn't discover annotation processors on the classpath. Lombok and the configuration processor
  are therefore declared once as `annotationProcessorPaths` in the root POM.
- `@ServiceConnection` only recognises the Testcontainers 2 classes (`org.testcontainers.neo4j.Neo4jContainer`,
  `org.testcontainers.postgresql.PostgreSQLContainer`).
- Jackson 3 throws unchecked `JacksonException`s, so `catch (IOException)` around `readValue` is gone.
- Nullness annotations come from JSpecify (`org.jspecify.annotations`), not `org.springframework.lang`.
