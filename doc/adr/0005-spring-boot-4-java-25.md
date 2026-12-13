# ADR 0005 — Spring Boot 4 and Java 25

*Status: accepted · 2026-12-13 · Findings: [B-1], [B-2], [B-5]*

## Context

The backends run on Spring Boot 3.5 and Java 17. OSS support for Boot 3.5 ended mid-2026 *(verify)*, and Java 17 is two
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
