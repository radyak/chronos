# ADR 0003 — One attribute-type catalogue, handlers verified against it

*Status: accepted · 2026-12-13 · Findings: [E-2], [C-23], [C-5], [L-5]*

## Context

Attribute types (`STRING`, `NUMBER`, `ENUM`, `DATENOTATION`, `WIKIQID`) are a small, common set shared by all services
and the UI. The set grows slowly and only through code, e.g. EDTF in phase 4, Stage 3. Today the per-type logic is
spread over if-chains and switches in HDS validation, HDS store mapping and several frontend templates ([E-2]). The
cases already disagree: the type check ignores `ENUM` and arrays ([C-23]), and FE and HDS use different date patterns.

All services and the UI are deployed together (ADR 0004), so a new type never meets an older consumer. Open string
ids that consumers tolerate would buy nothing. The real risk is **divergence and gaps**: a type that one side handles
and another doesn't, or handles differently.

## Decision

1. **One catalogue** of attribute types in the shared model: the `AttributeType` enum in `chronos-commons`. It is the
   only place where the set is listed. Each entry also states which definition constraints apply to it
   (`allowedValues`, `valuePattern`, `valueRange`).
2. **Handlers per concern, keyed by the catalogue entry:**
   - HDS `AttributeTypeHandler`: validate a value (element-wise for arrays), convert filter values, map from the store.
   - SDS `AttributeDefinitionHandler`: validate an attribute definition (e.g. `ENUM` requires `allowedValues`).
   - Frontend `ATTRIBUTE_TYPE_HANDLERS`: editor component and validators.
3. **Gaps fail mechanically:**
   - Backend registries check at startup that every catalogue entry has exactly one handler and fail otherwise. A
     plain unit test per service asserts the same, so CI catches it before a deploy.
   - The frontend registry is typed `Record<AttributeType, AttributeTypeHandler>` over the generated domain model
     ([X-1]). A missing type is a compile error.
4. **Divergence fails in tests:** one set of conformance fixtures per type (valid and invalid values and definitions)
   lives in the test-support module ([S-1]). The HDS, SDS and frontend handler tests all run against it.

Adding a type = one catalogue entry, one handler per concern, one fixture file. No `switch` outside the registries.

## Consequences

- The enum stays, and with it the stored SDS values; no Liquibase change.
- It is a closed set in the sense of rule §4. Extensibility comes from the handlers, consistency from the catalogue.
- Should an independently deployed consumer ever appear, the wire form is already the enum's name as a string. Only
  that consumer would need to tolerate unknown values.
