# ADR 0001 — Entry updates replace the entry (PUT)

*Status: accepted · 2026-12-13 · Findings: [C-7], [C-6]*

## Context

`PUT /api/data/admin/...` only sets the attributes present in the body. Attributes can't be removed, and validation
runs on the partial body instead of the resulting entry ([C-7]).

A partial update *could* remove values: a JSON Merge Patch (RFC 7396) keeps absent keys and removes keys sent as
`null`. Jackson keeps that difference in a `Map<String, Object>`. The cost lies elsewhere: three states per attribute
(absent, null, value), merge logic, and validation of a state that no request contains.

## Decision

Entry updates are a full replacement with PUT. The body is the complete new state of the entry's attributes. There is
no PATCH or merge endpoint.

## Consequences

- An attribute missing from the body is removed from the stored entry.
- Validation runs on the body, which is the resulting state.
- A non-changeable attribute must equal its stored value. Removing it counts as a change.
- A full replacement silently overwrites concurrent edits, so optimistic locking ([C-6]) is required. The version is
  server-owned and reset on input (rule §3), so it travels as `ETag` on reads and `If-Match` on PUT/DELETE: 412 on a
  mismatch, 428 without the header.
- Clients always send the whole entry. The admin form already holds it.
