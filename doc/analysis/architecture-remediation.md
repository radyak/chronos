# Architecture Remediation Plan

Tracks the fixes for the findings in [`architecture.md`](architecture.md) (IDs like [L-1] refer there). It is the
clean-up pass of [phase 4](../plan/phase%204%20-%20first%20release.md), Stage 1. Work happens on
`feature/GH-58_Architecture-maintenance`.

**How to use**

- Tick an item when its commit is in. Put the short hash behind it and mark the finding **(resolved)** in
  `architecture.md`.
- Commits follow the convention and name the findings: `fix(GH-58): Reset server-owned fields on create [C-2, C-3]`.
- Bug fixes come with a test that fails without them (rule §7). That's why section 1 comes first.
- *Interim* fixes patch a defect in code that a later section restructures. They must leave the code no worse (rule
  §8), e.g. no new branches over attribute types.
- The sections are ordered by dependency. The frontend items in 2 and 6 only depend on 1 and can be done in between.

## 0. Decisions

Record each as an ADR in `doc/adr/` ([DOC-3]) before starting the work it blocks.

| Decision | Blocks | Status |
|---|---|---|
| PUT replaces the entry, or merge/PATCH ([C-7]) | 4 | open |
| `type` separate from `labels`, or reject more than one label ([C-8]) | 4 | open |
| Attribute type as string id + `AttributeTypeHandler` SPI ([E-2]) | 3, 5 | open |
| API versioning (`/api/v1` or media type) before the shared model is reshaped | 3, 4 | open |
| Boot 4 / Java 21+ before or after the shared-model reshape ([B-1], verify the support dates) | 3 | open |

## 1. Safety net

- [ ] [T-4] Frontend: Vitest via `@angular/build:unit-test`, delete the boilerplate specs and `fdescribe`, run in CI.
  Align the Node version ([D-4]).
- [ ] [T-1] SDS: Postgres Testcontainer with Liquibase on and `ddl-auto=validate`. Fix the [C-18] gaps it surfaces.
- [ ] [T-2] HDS: one pinned, shared Neo4j container; mocks declared once; `TestDataManager` moved to `src/test`.
- [ ] [B-3] [B-4] [B-5] HDS inherits the root POM; plugins, properties and the `inContainer` profile defined once;
  one Testcontainers BOM.
- [ ] [B-2] Current springdoc, managed in the root only, plus a `/v3/api-docs` smoke IT.

## 2. Quick fixes

Security

- [ ] [S-1] Test JWT support and key move to a test-scoped module; per-run key pair; no token logging.
- [ ] [S-2] No-security profiles fail fast outside dev/test; H2 and devtools out of the prod jar.
- [ ] [X-4] `anonymous()` → `permitAll()` on public paths, with an IT for an authenticated call to a public endpoint.
- [ ] [S-3] Encode outbound URLs (`UriComponentsBuilder`); strict `^Q\d+$`.
- [ ] [S-6] Traefik dashboard not `insecure`; springdoc enabled via env; nginx security headers.
- [ ] [S-7] No exception text in error responses; no plain-text passwords outside local-dev defaults.

Backend

- [ ] [C-2] [C-3] `DataService` resets `elementId`/`_meta` on create; Neo4j uniqueness constraint on `key`.
- [ ] [C-4] Missing mandatory attribute → 400, not 500.
- [ ] [C-13] *Interim*: path key must match the body; client-sent ids are ignored on create and update.
- [ ] [C-14] Invert the default-attribute predicate; reserved keys are rejected with 400.
- [ ] [C-19] Commons error handler: 404 handler, `Size` args, JWT converter null-safety.
- [ ] [C-23] *Interim*: element-wise type check and a two-way array-shape check, with tests per type.
- [ ] [C-20] No `catch (NullPointerException)` in wiki; ui-service `ImagesController` handles an empty directory.
- [ ] [R-1] Timeouts on `SchemaClient` and `WikipediaApiClient`; remote errors → 502/503.

Frontend

- [ ] [C-10] Saving an entry keeps the type-specific attributes.
- [ ] [C-11] Delete dialogs return `'deleted' | 'cancelled'`.
- [ ] [C-12] Functional interceptors in the root `provideHttpClient`; `AuthInterceptor` deleted.
- [ ] [C-22] Small UI defects (`setDisabledState`, negative-year `valueRange`, backend errors, arrowheads, `start:mock`).

## 3. SDS and the shared schema model

- [ ] [L-1] [L-6] [C-13] REST reads and writes the shared schema model. A PO mapper in `persistence` resolves by key and
  never adopts client ids; graph expansion moves into `SchemaService`.
- [ ] [L-13] `business` works on the shared model; uniqueness via a repository port or the DB constraint.
- [ ] [L-5] References by type key, domain names instead of `*DTO`, attribute type as a string id.
- [ ] [L-7] [E-7] Framework-free exceptions; one advice per service plus `ExceptionMapper` beans.
- [ ] [E-5] `SchemaDefinitionRule` beans instead of `UniqueValidator`, including the missing checks.
- [ ] [E-6] One attribute-definition PO base and one mapper.
- [ ] [C-15] [C-16] [C-17] JPA mapping fixes, Spring `@Transactional`, cache the shared model, `allowedValues` storage.
- [ ] [L-8] [M-4] Misplaced dependencies; constructor injection in the touched classes.

## 4. HDS restructuring

- [ ] [L-3] [X-3] Entry, relation, meta info, query and result models move to `commons/model/{data,query}`.
- [ ] [L-2] [X-2] SDS layout `domain/entry/…`; `EntryRepository` port with a Neo4j adapter; no driver types outside
  `persistence`. Rename the monolith leftovers.
- [ ] [C-1] One transaction per use case (`executeWrite`/`executeRead` or `Neo4jClient`).
- [ ] [L-4] [E-4] `ValidationContext { operation, existingEntry, effectiveType }`; rules return errors, never throw.
- [ ] [E-3] [S-4] [E-8] Internal typed query validated against the schema; filter/operator translators; bounded
  page size and mesh limit; bind parameters; no magic values.
- [ ] [C-6] [C-7] [C-8] Optimistic locking, update semantics and labels as decided in section 0.
- [ ] [C-9] [M-2] [M-3] Smaller defects, TODOs without an issue, logging levels.

## 5. Attribute-type extension point

- [ ] [E-2] Backend `AttributeTypeHandler` beans (validate, convert, map from store). This replaces the [C-23] interim
  fix and the type switches in validation and `EntryMapper`.
- [ ] [E-2] Frontend `ATTRIBUTE_TYPE_HANDLERS` registry rendered via `NgComponentOutlet`.

## 6. Frontend structure

- [ ] [X-1] [L-11] Domain model generated from the services' OpenAPI specs; `*.dto.ts`/`*.ao.ts` removed; typed query
  serializer.
- [ ] [L-9] [L-10] `core/api`, `core/domain`, `features/*`; HTTP only in clients; import rules enforced by lint.
- [ ] [X-5] [X-6] [S-5] `bootstrapApplication`, lazy admin, `AuthPort`, dev/mock code via file replacement, role-checking
  guard.
- [ ] [L-12] [C-21] Form mappers out of components; immutable signal updates; typed forms.

## 7. Hygiene and docs

- [ ] [M-1] Dead code and unused dependencies.
- [ ] [T-3] [T-5] [T-6] Unit tests for rules, mappers and translators; missing negative cases; flaky tests.
- [ ] [X-8] [X-9] [B-6] Config naming, obsolete modules and files, Maven wrapper and enforcer.
- [ ] [DOC-1] [DOC-2] Stale docs; correct `CLAUDE.md` (mesh dedupe, "mirrored 1:1"). The phase-4 doc exists again.
- [ ] Re-review `architecture.md` against the code; Stage 1 is done when build and tests are green.

## Handed to later stages

Not done on this branch. Listed so that nothing gets lost.

| Finding | Stage |
|---|---|
| [X-7] design-system primitives, theme tokens; [M-5] a11y/i18n | 2 — Design system & UI kit |
| [C-5] schema-typed filter values, sortable date normalisation | 3 — EDTF (typed conversion is prepared in section 4) |
| [E-1] additive-only enforcement (`SchemaDiff` + `SchemaChangeRule`) | 5 — Schema governance |
| [B-1] platform upgrade (unless decided otherwise in section 0) | before 10 — Release |
| [X-3] commons split into modules; [D-1]–[D-4] containers and CI; [T-7] coverage gates | before 10 — Release |
| [O-1] observability, [P-1] scalability, API lifecycle, data ops (§11) | 10 — Release / after |
