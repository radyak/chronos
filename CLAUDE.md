# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What Chronos is

Chronos is a **structured history database** with query and visualization tooling. It is not a wiki of prose: historical entities (*entries*) and — equally important — the *relations* between them are modelled as a **graph** with schema-governed, typed attributes, so that correlations, parallelisms and lineages can be queried and rendered as infographics.

Two audiences are targeted:
* *professionals* who curate data
* *casual users* who browse, query and build graphics. Read access can be anonymous; write access requires an OAuth admin role.

### Project stage — read this before designing anything

The app is **pre-release and in build-up**. `doc/plan/phase 0..4` document the reasoning history; `doc/plan/phase 4 - first release.md` is the current, authoritative direction. The explicit engineering priority is **extensibility and agility over completeness**: open-closed and clean architecture win over shortcuts, because the past PoCs' "quick fixes" are precisely what phase 4 is now paying off ("design blots"). Concretely, when adding to this codebase:

- Prefer **new implementations of an existing abstraction** over branching inside existing code (e.g. a new `ValidationRule` bean rather than an `if` in `ValidationService`).
- Keep **layers separated**: `rest` (controllers) → `service` (domain) → `persistence`/`client` (I/O). Domain services must not leak Neo4j/JPA/HTTP types outward. Services and the UI talk in one **shared domain model** (lingua franca, in `chronos-commons`), not custom DTOs. It may be used in every layer; a **service-internal model** (e.g. JPA `*PO`s) is added only where there is a concrete need, not for layering's sake. A known outstanding defect from phase 2 is a mix of DTO / domain / "AO" objects — do not add to it.
- Anything that will grow (schema types, validation, query filters, chart/pipeline blocks) belongs behind an **extension point**, not in a switch.

Decisions already made in phase 4 that constrain design:

| Topic | Decision |
| --- | --- |
| Meta-model vs. schema | The **meta-model is code**; **entity/relation *types* are data** in the Schema Definition Service — extensible without redeployment. |
| Schema evolution | **Additive-only** by default (new optional attributes). Updates/removals/new mandatory attributes need migration and are an extension point. |
| Verifiability (sources/evidence) | *Not* part of the domain model and **no reification of relations**. It becomes an orthogonal sub-set of data nodes (e.g. `_evidence`) carrying `status` / `sources` / `verification`, per relation & entry — never per attribute. |
| Review & approval | **Not in the first release.** Later a separate review service (document DB, revision history, `proposed → in review → approved/published`) covering schema, entries and labels. Creation endpoints would then be locked down to that service — keep them isolated enough to allow it. |
| Fuzzy dates | Move toward **EDTF** rather than a homegrown notation. Today only a narrow subset exists (`ChronosDateSpecValidator`, `AttributeType.DATENOTATION`); calendar systems are an editing/query concern, storage stays on one standard. |
| Query-Transform-Display pipelines | Planned, deliberately shallow v1; typed blocks, versioned additive-only contracts. Nothing implemented yet. |

## Architecture

Quasi-microservices behind a Traefik gateway; every backend is an independent Spring Boot app sharing `chronos-commons`. `doc/architecture.md` has the diagram.

| Module | Port | Responsibility | Store |
| --- | --- | --- | --- |
| `chronos-frontend` | 4200 (dev) / nginx | Angular SPA, OAuth client | — |
| `chronos-gateway` | 5000 | Traefik routing by path prefix; `/` falls through to the UI | — |
| `chronos-schema-definition-service` (SDS) | 8090 | `/api/schema` — the governed **type registry** (types, attributes, relations) | Postgres + Liquibase |
| `chronos-historical-data-service` (HDS) | 8010 | `/api/data` — entries & relations, list/mesh queries, validation against the schema | Neo4j (Cypher-DSL) |
| `chronos-wiki-service` | 8050 | `/api/wiki` — Wikipedia/Wikidata lookup & summaries | none (cached) |
| `chronos-ui-service` | 8040 | `/api/ui` — public web app config (`app-config.json`) and jumbotron images | filesystem |
| `chronos-commons` | — | shared domain model (lingua franca; today only `model.schema.*`), error handling, JWT auth converter, dev/test JWT support and `DevModeGuard` | — |
| `chronos-dev-auth` | 7020 | mock OAuth2 server for local dev only | — |

Key flows:

- **Schema drives data.** HDS holds *no* compiled entity classes: an `Entry` is `labels` + `Map<String,Object> attributes` + `_meta`. On create/update, `ValidationService` fetches the type from SDS via `SchemaClient`, merges type attributes with the schema's `defaultAttributes`, and applies every `ValidationRule` bean. **Adding a constraint = adding a `@Component implements ValidationRule`** — `ValidationService` needs no change (its javadoc lists two still-missing rules: `valuePattern`, `valueRange`).
- **Query model.** `list` = flat, filtered, sorted, paged entries. `mesh` (POST) = entries *plus* relations, returned as `RelationRecord`s that the client dedupes. `CypherService` builds statements with Neo4j Cypher-DSL; `CypherClient` runs them; `EntryMapper`/`ResultExtractor` map back to the internal model. Filters live in `model.query.*` and are mirrored 1:1 in the frontend under `common/model/data/query`.
- **Caching.** SDS caches `allTypes`/`getTypeByKey` and evicts the whole cache on any write (`CachingConfig.CacheNames`).
- **Security.** Standard OAuth2 Authorization Code + PKCE. The SPA is the client; every backend is a resource server. `ChronosJwtAuthConverter` (commons) reads roles from `resource_access.${app.auth.client-id}.roles` and the username from `${app.auth.principle-attribute}`. Each service protects only its own `/**/admin/**` paths; everything else is `permitAll()` (not `anonymous()`, which would reject requests carrying a token). Note the admin role default differs per service (`chronos_client_admin`, `..._schema-admin`, `..._wiki-admin`).

### Frontend structure

Angular 21 (NgModule-based root, standalone components elsewhere), Bootstrap 5 + Bootswatch "minty" theme in `src/app/theme`, D3 for the network graph, `angular-oauth2-oidc` for auth. Layout: `common/` (reusable components, models, utils), `general/` (security, web config bootstrapped via `provideAppInitializer`), `modules/public|admin|dev`. The `dev` route (theme showcase) and the `mock` auth mode exist only in dev builds. There is **no design system or UI kit yet** — establishing one is an explicit phase 4 goal, so new UI should consolidate on the theme variables rather than add ad-hoc CSS.

## Commands

Backend (Java 25, Spring Boot 4, Maven, run from repo root unless stated):

```bash
mvn clean install                    # build all modules
mvn -B clean test                    # all tests (CI does this)
mvn -pl chronos-historical-data-service -am test                     # one module (-am builds chronos-commons too)
mvn -pl chronos-historical-data-service -am test -Dtest=ValidationServiceTest              # one class
mvn -pl chronos-historical-data-service -am test -Dtest='AdminDataApiCreateEntryIntegrationTest#canCreateMinimalEntry'
mvn -pl chronos-schema-definition-service spring-boot:run -Dspring-boot.run.profiles=no-security,in-memory-persistence
```

Frontend (`chronos-frontend/`, Node 24 per CI):

```bash
npm ci
npm run build            # production build into dist/chronos-frontend
npm run start:dev        # dev server, dev auth mode
npm run start:mock       # mocked auth + proxy.conf.json
npm test                 # Vitest via @angular/build:unit-test (watch mode; CI: npm test -- --watch=false)
```

Full local cluster (gateway on <http://localhost:5000>, Neo4j browser on 7474, adminer on 7000):

```bash
docker-compose up -d                 # all services, hot-reloaded from the mounted source tree
docker-compose up -d data-db         # just Neo4j, when running HDS from the IDE
bash dev/scripts/cleanup.sh          # remove target/ dirs (uses sudo; container-written files)
docker exec -i data-db cypher-shell -u neo4j -p password < dev/scripts/neo4j-clear.cql   # empty the dev Neo4j
```

API docs per service: `/v3/api-docs`, `/swagger-ui/index.html` — only served with `APP_API_DOCS_ENABLED=true` (set in `docker-compose.yaml`). Ready-made requests live in `dev/requests/*.http`.

## Operations

- **Config is env-var first** (`APP_*`, `PORT`), with Spring properties as the local-dev fallback; see `doc/deployment.md` for the auth and DB variables.
- **Spring profiles** (dev/test only). `no-security`, `test` and `test-security` weaken security: `DevModeGuard` (commons) refuses to start with them unless `app.dev-mode=true` (`APP_DEV_MODE`). `mvn spring-boot:run` sets it (root POM) and so do the test configs; in an IDE run configuration set it yourself; production never sets it.
  - `no-security`
  - `dev-security` (JWKS from the mock server)
  - `test-security`/`test` (JWTs signed with a key pair generated per run; `test-security` logs a user and an admin token at startup for `dev/requests`)
  - `local-persistence`
  - `in-memory-persistence`
  - `test-data`
  - `debug`
  - `prepare-migration`
  - `dev-*` (git-ignored)
  - `inContainer` is a *Maven* profile that redirects `target/` so container and host builds don't collide.
- **SDS DB migrations are Liquibase, never `ddl-auto`** (`ddl-auto=validate` in production config). The generation procedure — run with `prepare-migration`, then `mvn liquibase:generateChangeLog`, review, commit under `src/main/resources/db/changelogs/` — is documented in `chronos-schema-definition-service/README.md`.
- **Testing.** Integration tests extend a per-service `BaseIntegrationTest` (MockMvc + `TestJwtGenerator`). HDS and SDS ITs run against the real store type: one **Testcontainer per JVM** (Neo4j resp. Postgres, same image as `docker-compose.yaml`, `@ServiceConnection` on a static field started in the base class), shared by all IT classes through one cached Spring context — subclasses must not add profiles, bean overrides or containers. SDS runs Liquibase with `ddl-auto=validate` as in production; test config lives in `application-test.properties` so the main `application.properties` still applies. HDS mocks `SchemaClient` once in the base class (stubbed per test with fixtures from `src/test/resources/mock-responses/`), i.e. HDS tests never need SDS running. Every service has an `/v3/api-docs` smoke IT. JaCoCo runs in the `test` phase for every backend module (configured once in the root POM).
- **CI/CD.** `.github/workflows/build.yml` builds frontend and backend, then builds one Docker image per service (`radyak/<service>`); images are pushed to Docker Hub **only on a GitHub release** (secret `DOCKERHUB_TOKEN`).

## Conventions

- Branches `feature/GH-<issue>_Short-description`; commits `type(GH-<issue>): Message` (`feat`, `fix`, `doc`, `chore`; `No-Issue` when there is none). Work is issue-driven with PRs into `main`.
- **Architecture & code design rules are binding: `.claude/rules/architecture.md`** (KISS/readability first, layering, extension points, frontend structure, checklist).
- Java packages under `net.fvogel.chronos.<service>`; Lombok `@Data` on models (not on JPA entities); field `@Autowired` is legacy — new and touched classes use constructor injection. SDS uses a `domain/<aggregate>/{business,persistence,rest,service}` layout with `*PO` persistence entities — that is the cleaner reference layout; HDS still uses a flatter `model/service/rest/persistence` split.
- Document non-obvious decisions in `doc/` (`doc/adr/` for architecture decisions, `doc/issues.md` for defects with no GitHub issue, `doc/plan/` for direction). The architecture clean-up is tracked in `doc/analysis/architecture-remediation.md`.

## Known stale/rough spots (don't trust blindly)

- `doc/development.md` still describes the old monolith setup (frontend WebJar as a backend Maven dependency, one shared Neo4j) — no backend depends on `chronos-frontend` any more; it is packaged as its own nginx image.
- `doc/deployment.md` describes Postgres as *the* datastore; that applies to SDS only, HDS is Neo4j.
- `doc/structure.md` is an empty stub. `chronos-frontend/proxy.conf.json` targets `chronos-sds`/`chronos-hds`, which are not the container names in `docker-compose.yaml` (`schema`/`data`), and `docker-compose.dev-cluster.yaml` still deploys the old single `radyak/chronos` monolith image against a Neo4j container configured with Postgres volumes.
