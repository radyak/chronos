# ADR 0002 — An entry has exactly one type

*Status: accepted · 2026-12-13 · Findings: [C-8], [L-3]*

## Context

An entry carries a set of labels, but HDS treats the first one as its type (`labels.stream().findFirst()` on a
`HashSet`). With more than one label, validation, mapping and updates pick a random type ([C-8]). Real multi-typing
would need type intersections: merged attribute sets, conflicting constraints, and queries over several types.

## Decision

An entry has exactly one type, referenced by the type's key. Type intersections are not supported.

## Consequences

- The shared model carries a single `type` (type key) instead of a `labels` set ([L-3]). A set that may only hold one
  element would hide this rule. Requests without a type, or with an unknown one, are rejected with 400.
- Neo4j still stores the type as the node label. The persistence adapter may add technical labels (e.g. a common
  `:Entry` label for a key constraint that covers all types, see [C-2]). They never reach the domain model.
- Filters and statistics work on the one type.
- Should multi-typing become necessary, it gets a new ADR and an additive model change.
