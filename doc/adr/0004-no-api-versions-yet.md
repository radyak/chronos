# ADR 0004 — No API versions while all services deploy together

*Status: accepted · 2026-12-13 · Findings: §11 "API lifecycle" in `doc/analysis/architecture.md`*

## Context

The APIs (`/api/data`, `/api/schema`, …) are unversioned. All services and the UI are built and deployed together, so
every consumer always matches its provider. No external consumer exists.

## Decision

No API versions for now. If an independently deployed consumer appears (a public API, a separately released service),
the version goes into the **path**, after the service prefix: `/api/<service>/v<n>/…`. The gateway keeps routing by
`/api/<service>`.

## Consequences

- No version segment, no versioning config, no parallel versions to maintain.
- Shared-model changes still stay additive (rule §3). That covers short mismatches, e.g. a browser tab still running
  the previous SPA bundle during a deploy.
- Adding `v1` later is breaking only for consumers that don't exist yet.
- The lockstep deployment is an assumption that other decisions rely on (ADR 0003). If it changes, revisit both.
