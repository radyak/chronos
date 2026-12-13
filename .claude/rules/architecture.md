# Architecture & Code Design Rule

Binding rule for all code written or changed in this repository (backends, commons, frontend, build/ops).
It builds on `CLAUDE.md` (phase-4 decisions, module map) and is aligned with the review in
`doc/analysis/architecture.md` — finding IDs like [L-1] point there for the concrete counter-example.
That review documents the *current* state; it is a list of things **not** to copy.

## 1. Priorities

When principles conflict, decide in this order:

1. **Correct & secure** — data integrity and security are never traded for elegance.
2. **Simple & readable (KISS)** — the obvious solution a new contributor understands in one read wins.
   Prefer boring, explicit code over clever, generic code.
3. **Extensible** — open-closed *where the domain is known to grow* (§4), not speculatively.
4. **Separated** — concerns and layers have one direction of dependency (§3, §5).
5. **Transparent** — behaviour is visible in the code: no hidden magic, no magic values, no silent fallbacks.

"Extensibility over completeness" (`CLAUDE.md`) means: leave a clean seam instead of a shortcut.
It does **not** mean building frameworks for variants nobody asked for (YAGNI).

## 2. General design principles

**KISS & readability**

- Small classes and methods with one reason to change; guard clauses instead of nested `if`s.
- Names state intent in domain language (`Entry`, `SchemaType`, `AttributeDefinition`), no `Util`/`Helper`/`Manager`
  dumping grounds.
- Comments explain *why*, never *what*. No commented-out code, no dead code, no stale TODOs (link an issue:
  `TODO(GH-123)`).
- Prefer immutability: Java `record`s for the shared model and value objects, `readonly`/signals in TypeScript. No in-place mutation of
  shared state.
- One way of doing a thing per module. Consistency with neighbouring code beats a local improvement; repo-wide style
  changes are their own commit/PR.

**SOLID, applied pragmatically**

- *S* — a class does one thing: a controller maps HTTP, a service orchestrates a use case, a rule checks one constraint,
  a mapper converts.
- *O* — growth happens by adding an implementation (a bean, a provider), not by editing a switch (§4).
- *L* — implementations honour the interface contract; no "unsupported" implementations that throw.
- *I* — narrow interfaces; consumers depend only on what they call (e.g. a validation rule gets a `ValidationContext`,
  not the whole `CypherService` [L-4]).
- *D* — high-level code depends on abstractions it owns (repository port, `AuthPort`), adapters depend on frameworks.
  Introduce an abstraction only when it has a second implementation, isolates an external system, or is a named
  extension point.

**Transparency**

- Explicit types instead of magic values: no `"null"` strings, `sortBy=random`, string-encoded operators [E-8].
- Fail loudly and early: validate at the edge, reject unknown/unsupported input with a 4xx, never swallow exceptions or
  use `catch (NullPointerException)` as control flow [C-20].
- Server-owned data is set by the server only (ids, `_meta`, versions, timestamps) [C-2, C-3].
- Configuration via `@ConfigurationProperties` / environment variables (`APP_*`); no hard-coded URLs, schemes, roles or
  credentials.
- Log at the right level: `DEBUG` for per-request detail, `INFO` for lifecycle, parameterised messages, never tokens or
  personal data [S-1, M-3].

## 3. Backend layering

**Two kinds of model**

- **Shared domain model** — the *lingua franca*, for now in `chronos-commons` (`net.fvogel.chronos.commons.model.<area>`,
  e.g. `schema`, `data`, `query`, `wiki`). Services use it to talk to each other *and* to the UI: request and response
  bodies of every REST endpoint, inter-service clients, and the frontend's domain model (§5) [L-3, L-5, X-1]. There are
  no per-service request/response DTOs for data the shared model can represent. A service that needs a new concept on
  the wire adds it to the shared model.
    - Plain data: Java `record`s (Lombok `@Data` classes until migrated), named in domain language without
      `DTO`/`Response` suffixes. Jackson and Bean Validation annotations are allowed because it is the wire format;
      JPA, Neo4j and Spring annotations are not.
    - **Additive-only**; consumers tolerate unknown fields. Services and the UI deploy together, so the API carries
      no version (ADR 0004).
    - Sets that every service must handle alike (attribute types) are one catalogue in the shared model. Each
      consumer's handlers are verified complete against it and tested against shared conformance fixtures (ADR 0003)
      [E-2].
    - Cross-references use business keys (type key, entry key), not surrogate store ids. Store ids (`id`, `elementId`)
      are opaque, server-owned identifiers at most.
    - Server-owned fields (`id`, `elementId`, `_meta`, versions, timestamps) are part of it, because consumers read
      them. The receiving service therefore ignores or overwrites them on input: create never adopts them, update takes
      its identity from the path [C-2, C-3, C-13]. Don't hide them with `@JsonProperty(access = READ_ONLY)`; that would
      also hide them from consuming services.
    - Result shapes that are domain concepts (a schema graph, a query result echoing its query) belong to it too. Pure
      transport concerns (the shared error model, binding of query parameters) don't need to.
- **Internal model** — a service-owned class in `business`, or `*PO`/store records in `persistence`. It is introduced
  only for a concrete reason, never for the sake of layering: every mapping adds code, complexity and indirection.
  Reasons that justify one:
    - The store needs its own representation. JPA `*PO`s carry annotations and relationships; the shared model is never
      annotated for persistence [L-1].
    - The logic needs a shape the shared model doesn't offer. Examples are an effective type with attribute lookup by
      key [E-4], or a query whose values are converted to their schema types and whose property names are validated
      [C-5, S-4].
    - The service must control data that resetting a few fields on the shared model can't protect.

  Otherwise every layer, `business` included, works on the shared model directly. HDS rules validating a shared `Entry`
  against a shared `Type` are an example.
    - Where an internal model exists, its mapper sits where the shared model enters or leaves the code that needs it
      (PO mappers in `persistence`). Mappers only convert, they don't decide.
    - `*PO` and internal-model objects are never bound as REST bodies or exposed to other services.

**Package layout** (the SDS reference layout; HDS/wiki/ui converge on it when touched [X-2]):

```
net.fvogel.chronos.<service>
├── config/                       Spring wiring, security, caching, properties
├── shared/                       service-wide cross-cutting code (error handling, …)
└── domain/<aggregate>/
    ├── rest/                     controllers (bind/return the shared model), query-parameter binding
    ├── service/                  use cases, transactions, orchestration
    ├── business/                 rules, domain exceptions, internal model where justified — framework-free
    ├── persistence/              repositories/adapters, *PO entities, Cypher, store ↔ model mappers
    └── client/                   outbound HTTP adapters; third-party payloads (`Wikipedia*Response`)
```

**Dependency direction:** `rest → service → business ← persistence / client`.
`business` itself imports neither Spring Web, JPA, Neo4j, Jackson nor HTTP types. It may use the shared model, whose
Jackson annotations are only serialization hints.

| Layer         | Must                                                                                                                                                                         | Must not                                                                                                                                                                         |
|---------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `rest`        | validate input (Bean Validation, bounds like `@Max` on page size), bind and return the shared model, delegate                                                                | contain business logic, query assembly or graph traversal [L-3, L-6]; bind `*PO` or internal-model objects as bodies [L-1]; define custom DTOs for data the shared model carries |
| `service`     | own the unit of work (`org.springframework…@Transactional`, `readOnly` for reads) [C-1, C-15]; reset server-owned fields on input; orchestrate rules and ports               | build queries, know driver/HTTP types [L-2]                                                                                                                                      |
| `business`    | hold the domain rules (and an internal model where justified); throw framework-free exceptions                                                                               | carry `@ResponseStatus`, Jackson or JPA annotations itself [L-7]; depend on `persistence`, `config` or web types [L-13]                                                          |
| `persistence` | encapsulate the store; accept and return shared- or internal-model types; use bind parameters (`Cypher.parameter`)                                                           | leak `Result`, `Record`, `Node`, `Statement` or `*PO` upward [L-2]; annotate the shared model for persistence; mutate the objects passed in [C-9]                                |
| `client`      | set timeouts, encode URIs (`UriComponentsBuilder`), map remote errors to domain exceptions (→ 502/503) [R-1, S-3]; return the shared model or map third-party payloads into it | return raw third-party payloads to the service                                                                                                                                  |

**Endpoints**

- Update endpoints bind the path identifier to the body and resolve children by business key, never by client-sent
  id [C-13, L-1].
- The service resets server-owned fields arriving in a shared-model body before any logic sees them. On create the
  server sets them; on update they come from the stored state [C-2, C-3].

**Errors** — domain exceptions are plain Java; HTTP status mapping happens in exactly one `@RestControllerAdvice` per
service (or via `ExceptionMapper` beans) [L-7, E-7]. Error responses carry stable `org.chronos.*` message codes, never
internal exception text [S-7].

**Dependency injection** — constructor injection (`@RequiredArgsConstructor`, `final` fields) for new and touched
classes so that rules, mappers and services are unit-testable without Spring [M-4]. Field `@Autowired` is legacy.

**Persistence specifics**

- SDS schema changes via Liquibase only; every column has the same default/nullability as the Java model; constraints (
  uniqueness, FKs) live in the DB as backstop [C-18].
- No Lombok `@Data` on JPA entities (`@Getter/@Setter` + explicit id-based `equals/hashCode`) [C-15].
- Cache immutable shared- or internal-model objects, never attached entities [C-16].

**`chronos-commons`** contains only what is shared across service boundaries: the shared domain model, the error
model and the security auto-configuration. Internal models, service-specific logic and test-only code never go there
[X-3, S-1]. A concept that crosses a service boundary, including the one to the UI, belongs to the shared model even if
only one service produces it. A concept used only inside one service lives in that service.

## 4. Extension points (open-closed)

Things that are known to grow — schema types, attribute types, validation, schema-change policy, query
filters/operators, error mappings, chart/pipeline blocks — go behind an extension point. Standard shape, nothing
fancier:

- **Backend:** an interface in `business` + one `@Component` per variant + injection as `List<…>` or a registry keyed by
  a string id or catalogue entry.
  Adding a variant = adding one class; no existing class changes.
    - `ValidationRule` (exists) — rules receive a `ValidationContext { operation, existingEntry, effectiveType }` and
      *return* errors instead of throwing [E-4].
    - `SchemaChangeRule` over a `SchemaDiff` enforces additive-only evolution; migrations unlock non-additive changes
      later [E-1].
    - `AttributeTypeHandler` (validate, convert, map from store) keyed by the `AttributeType` catalogue entry; the
      registry fails at startup if an entry has no handler [E-2].
    - `FilterTranslator` / operator translators for query filters [E-3]; `ExceptionMapper` for error handling [E-7].
- **Frontend:** an `InjectionToken` multi-provider registry (e.g. `ATTRIBUTE_TYPE_HANDLERS`, error message templates),
  rendered via `NgComponentOutlet` instead of `@switch` on enums.

A `switch`/`if`-chain over a growing set (attribute types, operators, filter kinds) is allowed in **exactly one place**:
the registry that dispatches. Fixed, closed sets (HTTP methods, sort direction) may use plain enums and switches.

Unsupported combinations are rejected explicitly (400), never silently ignored [E-3].

## 5. Frontend layering

**Target structure** (migrate area by area; within a not-yet-migrated area stay consistent with neighbours, but obey the
dependency rules):

```
src/app/
├── core/api/          HTTP clients (speak the domain model), interceptors  ← only place using HttpClient
├── core/domain/       domain model (= shared model, generated), stores (signals)
├── core/auth/         AuthPort + implementations
├── common/ui/         design-system primitives (form-field, data-table, paginator, resource-state, …)
├── features/public/   anonymous views
├── features/admin/    admin views (lazy-loaded, guarded by role)
└── theme/             tokens, bootstrap overrides, utilities
```

**Dependency direction:** `features → core, common/ui`; `common/ui → theme` only. `common` and `core` never import from
`features` [L-9]; features don't import each other. Where shared UI needs feature behaviour, inject an abstract port.

- **Domain model**: the frontend uses the backend's shared domain model as its own domain model. It is generated from the
  services' OpenAPI specs, not hand-written, and clients send and receive it directly. There is no second DTO/AO layer
  next to it [X-1, L-11]. Fields are non-optional where the backend guarantees a value.
- **Components** render and delegate. Mapping, parsing and business rules live in tested mappers/services. Where the domain
  model doesn't fit a view (form values, graph nodes), the feature uses its own shape, mapped from and to the domain
  model in such a mapper (`EntryFormMapper`) [L-12]. Elsewhere components use the domain model directly.
- **HTTP** only in clients, with `HttpParams` (never string-interpolated URLs) [L-10].
- **State**: signals; update immutably via `set`/`update` with new objects — no in-place mutation of resource
  values [C-21]. One store per resource with explicit `reload()` instead of ad-hoc caches.
- **Angular style**: standalone components, `inject()`, `input()/output()`, typed reactive forms, functional
  interceptors registered in the root `provideHttpClient(withInterceptors(…))` [X-5, C-12].
- **UI**: build on `common/ui` primitives and theme tokens (CSS custom properties); no hard-coded colours or repeated
  label/input/feedback markup [X-7]. Interactive elements are keyboard-accessible and labelled [M-5].
- **Dev/mock code** (showcase, auth mock) is excluded from production bundles via environment file replacement, not
  runtime `isDevMode()` checks [X-6].
- Async UI flows return typed results (`'deleted' | 'cancelled'`), never `undefined` [C-11].

## 6. Security by design

- Every service uses the shared, parameterised security filter chain: public paths `permitAll()`, admin path prefix and
  role from config [X-4].
- Profiles that weaken security (`no-security`, test JWT minting, H2 console) never ship in production artifacts — they
  live in test sources or are guarded by a fail-fast check [S-1, S-2].
- All anonymous inputs are bounded (page size, result limits, query depth) and property names are validated against the
  schema [S-4].
- No secrets in code, properties or compose files beyond clearly local-dev defaults.

## 7. Testing

- Every rule, mapper, translator and parser gets a plain unit test (no Spring context). Integration tests cover HTTP
  contracts, security and persistence against the real store type (Testcontainers, Liquibase on) [T-1, T-3].
- Every bug fix comes with a test that fails without it; negative/edge cases are part of the definition of done [T-5].
- Test helpers live in `src/test` or a test-scoped module, never in `src/main` [T-2, S-1].
- Frontend tests run in CI; no boilerplate specs, no `fdescribe` [T-4].

## 8. Checklist before finishing a change

- [ ] Is this the simplest solution that keeps the layers clean? Could a new contributor follow it in one read?
- [ ] Services and the UI exchange the shared domain model, with no custom DTOs. An internal model exists only where it
  earns its mapping (store representation, different shape, controlled data).
- [ ] No framework, driver, PO or HTTP type crosses a layer boundary; no feature import from `common`/`core`.
- [ ] Growing sets extended by a new implementation, not by a new branch.
- [ ] Server-owned fields cannot be set by clients; inputs are validated and bounded; errors are 4xx with message codes.
- [ ] Schema and shared-model changes are additive-only and backwards-compatible.
- [ ] Tests added (unit for logic, IT for contract); no test code in `src/main`.
- [ ] No new instance of a pattern listed in `doc/analysis/architecture.md`; if one was touched, it was fixed or left no
  worse.
- [ ] Non-obvious decisions are documented (`doc/`, ADR) and `CLAUDE.md` is still accurate.
