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

Recorded as ADRs in [`doc/adr/`](../adr) ([DOC-3]).

| ADR                                             | Decision                                                                                                                | Affects |
|-------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|---------|
| [0001](../adr/0001-put-replaces-entries.md)     | Entry updates are a full replacement (PUT); optimistic locking via `ETag`/`If-Match`                                    | 4       |
| [0002](../adr/0002-one-type-per-entry.md)       | An entry has exactly one type; the shared model carries `type` instead of `labels`                                      | 4       |
| [0003](../adr/0003-attribute-type-catalogue.md) | One attribute-type catalogue in commons; per-concern handlers verified complete against it; shared conformance fixtures | 5       |
| [0004](../adr/0004-no-api-versions-yet.md)      | No API versions while everything deploys together; later in the path, `/api/<service>/v<n>`                             | —       |
| [0005](../adr/0005-spring-boot-4-java-25.md)    | Spring Boot 4 and Java 25, right after the safety net                                                                   | 1       |

## 1. Safety net and platform

- [x] [T-4] Frontend: Vitest via `@angular/build:unit-test`; 18 boilerplate specs and the `fdescribe`s removed; tests
  run in CI. Node was already 24 in CI ([D-4] part).
- [x] [T-1] SDS: Postgres Testcontainer with Liquibase on and `ddl-auto=validate`, no `enable_lazy_load_no_trans`.
  No [C-18] gap surfaced as a failure, so [C-18] stays open in section 3.
- [x] [T-2] HDS: one pinned, shared Neo4j container and Spring context (HDS suite 2:21 → 0:30 min); `SchemaClient`
  mocked once; per-test seeding in `src/test` (`TestDatabase`). The main `TestDataManager` stays for the dev
  `test-data` profile only; `cleanup.cql` became the batched `dev/scripts/neo4j-clear.cql` for the local dev DB.
  Containers are singletons started in a static block, not `@Testcontainers`/`@Container`: those stop the
  container after each class while the cached context keeps its port, which broke the second IT class.
- [x] [B-3] [B-4] [B-5] HDS inherits the root POM; `java.version`, JaCoCo, the Boot plugin config and the
  `inContainer` profile defined once; Testcontainers from the Boot BOM, pinned to 1.21.4 because Docker 29 on the
  GitHub runners rejects 1.21.3. Starters that commons already brings stay
  declared in the services on purpose: [X-3] will make commons dependency-light.
- [x] [B-2] springdoc 2.8.17, managed in the root only; `/v3/api-docs` smoke IT per service (2.2.0 returned 500).
- [x] [B-1] [B-2] [B-5] Spring Boot 4.2 and Java 25 (ADR 0005): Jackson 3, springdoc 3.3, Testcontainers 2 (pin
  dropped), Boot 4 starters, annotation processors declared in the root; Dockerfiles, compose dev images and CI on
  Java 25. Details in the ADR's implementation notes.

## 2. Quick fixes

Security

- [x] [S-1] Per-run key pair; the committed dev key and its `.gitguardian.yaml` exception are gone; 12 h token expiry.
  *Changed on purpose:* test JWT support stays in commons main, because local development uses it (profile
  `test-security`). Instead of moving it to a test-scoped module, it falls under the [S-2] guard. Only that profile
  logs tokens (`DevTokenLogger`); they are valid for the logging instance only. `dev/requests` takes them as
  `{{admin_token}}`.
- [x] [S-2] `DevModeGuard` (commons) refuses to start with `no-security`, `test` or `test-security` unless
  `app.dev-mode=true` (`APP_DEV_MODE`). `spring-boot:run` sets it in the root POM, the test configs set it, production
  never does. H2 and the H2 console are excluded from the SDS boot jar; devtools already were (Boot default).
- [x] [X-4] `anonymous()` → `permitAll()` everywhere, `NoSecurityConfig`s included; ITs for an authenticated call to a
  public endpoint in HDS (403 before), SDS and wiki. The shared filter chain stays with [X-3].
- [x] [S-3] Wiki and HDS clients build URIs with `UriComponentsBuilder` and fully encoded URI variables, with unit
  tests against `MockRestServiceServer`; strict `^Q\d+$`.
- [x] [S-6] Traefik dashboard not `insecure`; springdoc off unless `APP_API_DOCS_ENABLED` (on in compose and the
  tests); nginx sends CSP, `nosniff`, `X-Frame-Options`, `Referrer-Policy` and hides its version. The CSP forbids
  inline scripts, so critical-CSS inlining is off in the production build. TLS, rate limiting and the explicit
  `/api/data` route remain for the production gateway config.
- [x] [S-7] Parser messages no longer reach error responses. SDS Liquibase plugin and HDS `local-persistence`
  credentials are overridable local-dev defaults that match compose. Ports, container users and the ui-service frame
  options remain with [D-1].

Backend

- [x] [C-2] [C-3] `DataService` ignores a client `elementId` and `_meta` on create; update takes the entry from the path
  key, the client's `elementId` is ignored. *Moved:* the Neo4j uniqueness constraint on `key` goes to [C-8]. Entries
  have no common label yet, and per-type constraints would have to be dropped again. *Found on the way:* since the
  Jackson 3 upgrade, `_meta` was missing from all HDS responses, because Jackson 3 derives no property from
  `get_meta()`. `Entry` and `Relation` name it explicitly now.
- [x] [C-4] Missing mandatory attribute → 400, not 500.
- [x] [C-13] *Interim*: SDS `SchemaService.create`/`update`; the path key must match the body (400 `PathMatch`); client
  ids are ignored, attributes and relations resolve by key within the stored type. *Not yet:* the update response is
  still built from the saved body (now with the stored ids). Reading the stored type back in the same request sees
  Hibernate's merge copies of new relations. That is fixed by the PO mapper in section 3.
- [x] [C-14] Predicate inverted; default attribute keys on types and relations → 400 `Reserved` (frontend message
  added). The check sits in `SchemaService` until [E-5] brings `SchemaDefinitionRule` beans.
- [x] [C-19] Commons error handler: own 404 handler for `NoResourceFoundException`, `Size` args type-checked, JWT
  converter null-safe (constructor injection; a blank principle attribute means `sub`, as the ui-service sets none).
- [x] [C-23] *Interim*: element-wise type check and a two-way array-shape check, with tests per type.
- [x] [C-20] No `catch (NullPointerException)` in wiki; ui-service `ImagesController` answers 404 for a missing or empty
  directory and streams the file.
- [x] [R-1] Timeouts on `SchemaClient` and `WikipediaApiClient` (`APP_*_CONNECT_TIMEOUT`/`READ_TIMEOUT`); remote
  errors → 502, unreachable → 503 (`RemoteService*Exception` in commons). An unknown type in SDS (404) is a 400
  `NO_UNKNOWN_TYPE` in HDS. Retries, circuit breakers and a schema cache stay with [O-1]/[P-1].

Frontend

- [x] [C-10] Saving an entry keeps the type-specific attributes (`EntryFormMapper`). A failed save no longer rebuilds
  the
  form. *Not yet:* array attributes still have single-value inputs, so changing one is rejected by HDS (`IS_ARRAY`).
- [x] [C-11] Delete dialogs return `'deleted' | 'cancelled'`; all four callers only leave or reload on `'deleted'`.
- [x] [C-12] Functional `httpErrorInterceptor` (`core/api`) in the root `provideHttpClient`, for all requests;
  `AuthInterceptor` deleted. `withInterceptorsFromDi()` stays, because the token interceptor of `OAuthModule` needs it.
- [x] [C-22] Small UI defects: `setDisabledState`, negative `valueRange` limits (`parseValueRange`), backend errors on
  all
  entry inputs, arrowheads, navbar user name. `start:mock` is removed with its auth mock: compose
  runs the dev server with reload and a mock OAuth server. The repeated
  `allTypes()` requests remain for the schema store in section 6.

## 3. SDS and the shared schema model

- [ ] [L-1] [L-6] [C-13] REST reads and writes the shared schema model. A PO mapper in `persistence` resolves by key and
  never adopts client ids; graph expansion moves into `SchemaService`. Create and update respond with the stored state.
- [ ] [L-13] `business` works on the shared model; uniqueness via a repository port or the DB constraint.
- [ ] [L-5] References by type key, domain names instead of `*DTO`.
- [ ] [L-7] [E-7] Framework-free exceptions; one advice per service plus `ExceptionMapper` beans.
- [ ] [E-5] `SchemaDefinitionRule` beans instead of `UniqueValidator`, including the missing checks.
- [ ] [E-6] One attribute-definition PO base and one mapper.
- [ ] [C-15] [C-16] [C-17] [C-18] JPA mapping fixes, Spring `@Transactional`, cache the shared model, `allowedValues`
  storage, changelog defaults and unique constraints.
- [ ] [L-8] [M-4] Misplaced dependencies; constructor injection in the touched classes.

## 4. HDS restructuring

- [ ] [L-3] [X-3] Entry, relation, meta info, query and result models move to `commons/model/{data,query}`; a single
  `type` instead of `labels` (ADR 0002).
- [ ] [L-2] [X-2] SDS layout `domain/entry/…`; `EntryRepository` port with a Neo4j adapter; no driver types outside
  `persistence`. Rename the monolith leftovers.
- [ ] [C-1] One transaction per use case (`executeWrite`/`executeRead` or `Neo4jClient`).
- [ ] [L-4] [E-4] `ValidationContext { operation, existingEntry, effectiveType }`; rules return errors, never throw.
- [ ] [E-3] [S-4] [E-8] Internal typed query validated against the schema; filter/operator translators; bounded
  page size and mesh limit; bind parameters; no magic values.
- [ ] [C-7] PUT replaces the attributes: missing ones are removed, validation runs on the body (ADR 0001).
- [ ] [C-6] Optimistic locking: `ETag` on reads, `If-Match` required on PUT/DELETE, 412/428 (ADR 0001).
- [ ] [C-8] Exactly one type per entry; technical `:Entry` label and the Neo4j uniqueness constraint on `key` ([C-2],
  ADR 0002).
- [ ] [C-9] [M-2] [M-3] Smaller defects, TODOs without an issue, logging levels.

## 5. Attribute-type extension point

Follows ADR 0003.

- [ ] [E-2] Catalogue: `AttributeType` in commons states the applicable definition constraints per type.
- [ ] [E-2] Conformance fixtures per type (valid/invalid values and definitions) in the test-support module ([S-1]).
- [ ] [E-2] HDS `AttributeTypeHandler` beans (validate, convert, map from store) replace the [C-23] interim fix and the
  type switches in validation and `EntryMapper`. The registry fails at startup on a missing or duplicate handler.
- [ ] [E-2] SDS `AttributeDefinitionHandler` beans replace the per-type definition checks; same registry check.
- [ ] [E-2] Frontend `ATTRIBUTE_TYPE_HANDLERS` typed `Record<AttributeType, …>` (needs the generated model, [X-1]),
  rendered via `NgComponentOutlet`.
- [ ] [E-2] HDS, SDS and frontend handler tests run against the conformance fixtures.

## 6. Frontend structure

- [ ] [X-1] [L-11] Domain model generated from the services' OpenAPI specs; `*.dto.ts`/`*.ao.ts` removed; typed query
  serializer.
- [ ] [L-9] [L-10] `core/api`, `core/domain`, `features/*`; HTTP only in clients; import rules enforced by lint.
- [ ] [X-5] [X-6] [S-5] `bootstrapApplication`, lazy admin, `AuthPort`, dev/mock code via file replacement,
  role-checking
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

| Finding                                                                               | Stage                                                |
|---------------------------------------------------------------------------------------|------------------------------------------------------|
| [X-7] design-system primitives, theme tokens; [M-5] a11y/i18n                         | 2 — Design system & UI kit                           |
| [C-5] schema-typed filter values, sortable date normalisation                         | 3 — EDTF (typed conversion is prepared in section 4) |
| [E-1] additive-only enforcement (`SchemaDiff` + `SchemaChangeRule`)                   | 5 — Schema governance                                |
| [X-3] commons split into modules; [D-1]–[D-4] containers and CI; [T-7] coverage gates | before 10 — Release                                  |
| [O-1] observability, [P-1] scalability, data ops (§11)                                | 10 — Release / after                                 |
| API versions (ADR 0004)                                                               | when an independently deployed consumer appears      |
