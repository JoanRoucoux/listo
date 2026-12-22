# AGENTS.md

Guidance for AI coding agents working in this repository. See the [README](README.md) for the full project overview.

## Project

Listo: Spring Boot 4.2 / Java 25 backend in hexagonal architecture with these modules: **api, domain, adapter, schema**. Base package: `com.roucoux.listo`.

**There is no parent pom.** The root `pom.xml` is an aggregator (`<modules>` only) and no module declares it as a `<parent>`; each module is parented by `spring-boot-starter-parent` with an empty `<relativePath/>` and carries its own dependencies, versions and quality plugins. The duplication of the quality block (Spotless, JaCoCo, Failsafe) across modules is **deliberate**; it is what makes a module extractable into its own repository. Keep the copies in sync; do not factor them out into the root.

## Commands

| Command                                        | Purpose                                                   |
| ---------------------------------------------- | --------------------------------------------------------- |
| `./mvnw verify`                                | Build, unit + integration tests, ArchUnit, coverage check |
| `./mvnw verify -DskipITs`                      | Everything except the Testcontainers tests (no Docker)    |
| `./mvnw spotless:check` / `spotless:apply`     | Formatting check / fix (palantir-java-format)             |
| `./mvnw spring-boot:run -pl listo-api`   | Run the API locally                                       |

Before considering a change done, run the same pipeline as CI: `spotless:check` then `verify` (needs Docker for the `*IT` tests).

## Architecture

- `listo-domain`: **zero compile-scope dependencies**, pure Java, no Spring, no JPA; a Maven guarantee, not just a convention. `model/`, `exception/` (`business/` holds the abstract `BusinessException` base, extending `RuntimeException`, alongside its concrete subclasses; `technical/` holds `TechnicalException` the same way), `port/in/`, `port/out/`, `service/`. Domain services are plain classes, instantiated by the composition roots in the application modules. A port and its failure contract live together. Today only the two exception bases exist.
- `listo-adapter`: outbound adapters, each split by role (`properties/`, `config/`, `adapter/` for a client; `entity/`, `repository/`, `adapter/` for persistence, even where it means an `adapter.adapter` package name), depending on `listo-domain` at **compile scope**. `ArchitectureTest` checks the same boundaries again once the application is assembled. Today it holds the use case logging and the JPA and PostgreSQL dependencies.
- `listo-api`: Spring Boot main, `application/` (`controller/` = controllers implementing the **generated** interfaces, `mapper/` = domain<->DTO mapping, **one class per resource, never a shared mapper**, `exception/` = the `@RestControllerAdvice`), `infrastructure/config/` (security, and **one `XxxDomainConfig` per slice**). Depends on `listo-adapter` at **runtime scope only**: adapters are wired into the context but invisible at compile time. The advice maps `BusinessException` -> 422 and `TechnicalException` -> 502; 401/403 are left to Spring Security. The OpenAPI contract lives in this module, not at the repository root.
- `listo-schema`: Liquibase changelogs only, no Java code. Owns the schema and is applied out-of-band, by ops or a pipeline (the `schema` compose service, or `./mvnw liquibase:update -pl listo-schema`); **no running application ever migrates the database**. The application modules depend on it at **test scope only** (never widen, never add it to `listo-adapter`), purely so their integration tests can migrate their own throwaway Testcontainers database against the real changelog before `ddl-auto: validate` checks it.
- **The migration password never goes on a command line**: `listo-schema`'s `liquibase.url`, `liquibase.username` and `liquibase.password` are Maven properties defaulting to the local compose database, and exporting `LIQUIBASE_PASSWORD` activates the `password-from-environment` profile. A `-Dliquibase.password=` shows in `ps` and in image history.
- **The `schema` compose service is a one-shot migration image** (`listo-schema/Dockerfile`, offline after build, `LIQUIBASE_PASSWORD` for the password). `schema-applied` exists because `docker compose up --wait` returns while a one-shot container still runs: it only becomes healthy once `schema` completed successfully, and its `org.springframework.boot.ignore` label keeps Spring Boot's Docker Compose support from treating it as a service. A changed changeset needs `docker compose up -d --build schema`.
- `com.roucoux.listo.generated.*` is build output of openapi-generator: never edit it, edit the spec and rebuild. Contract-first: the spec changes before the code.
- The hexagonal rules are law, enforced by the ArchUnit tests in the application modules.

## Conventions

- Commits follow [Conventional Commits](https://www.conventionalcommits.org).
- No comments in code and configuration; generator markers and `# vX.Y.Z` after action SHAs are the only exceptions. A trap goes in Gotchas.
- Formatting is Spotless/palantir; records for immutable data; constructor injection without Lombok. A [lefthook](https://lefthook.dev) pre-commit hook runs `spotless:apply` and re-stages the result automatically (`lefthook install` once after cloning).
- A `TechnicalException` message names the dependency, never the upstream response; the full text goes to the log through the cause.
- Every error body is a problem detail (`application/problem+json`), 400 included: a constraint violation on a path or query parameter answers 400 (`ApiExceptionHandler`), not 500.
- `SecurityConfig` opens `/actuator/health/**` only; everything else needs authentication and no sign-in method exists yet. `UserDetailsServiceAutoConfiguration` is excluded on `Application`, so Boot creates no default user. CSRF is enabled with `CsrfConfigurer::spa`: the token lives in the `XSRF-TOKEN` cookie, readable by the client, which sends it back in the `X-XSRF-TOKEN` header; no server session is involved. An unsafe request without it answers 403, signed in or not. The contract declares `GET /session`; no controller implements `SessionApi` yet.
- Sibling modules are depended on through an explicit version property (`listo-domain.version` and friends), never `${project.version}`; that would silently mean the wrong thing once a module is extracted.
- Schema changes only through `listo-schema`'s Liquibase changesets (`ddl-auto: validate` will fail otherwise). New changesets are Liquibase formatted SQL files (`--liquibase formatted sql`, then `--changeset listo:003-add-index`): ids are sequential and descriptive, the author is the application name. `changelog-master.xml` stays XML (`includeAll`).

## Logging

- Every call to an inbound port is logged once by `UseCaseLoggingPostProcessor` (`listo-adapter`, `adapter/logging/`), which wraps each `..domain.service..` bean in a class-based proxy. Logger `com.roucoux.listo.usecase`, INFO on success, WARN without stack on failure, with the fields `useCase`, `method`, `outcome`, `durationMs` and `exception`. The failure line carries the exception class only, never its message: a domain message can hold a quantity. Do not add a log line that only repeats it.
- The domain logs through `java.lang.System.Logger`, which keeps it free of dependencies; `slf4j-jdk-platform-logging` routes it to Logback in the applications. Build the message before the call: the `log(Level, String, Object...)` overload goes through `MessageFormat` and breaks on braces and quotes. The domain test run silences JUL through `src/test/resources/logging.properties`, wired by surefire.
- A stack trace is logged once, at the exit point: `ApiExceptionHandler` for a 502. A business refusal never carries a stack.
- Never log use case arguments, return values, amounts or quantities.
- Production writes ECS JSON: set `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` in the environment; local stays plain text. Micrometer Tracing over OpenTelemetry (`spring-boot-starter-opentelemetry`, sampling 1.0) puts `traceId` and `spanId` on every line. Export is off through `management.tracing.export.otlp.enabled: false` and `management.otlp.metrics.export.enabled: false`, never through `management.tracing.export.enabled: false`, which in Spring Boot 4 also removes the propagator and hides the text-format correlation prefix; `logging.expect-correlation-id: true` keeps that prefix. `TraceIdResponseFilter` (`infrastructure/tracing/` in the API module, registered by `TracingConfig` rather than as a `@Component`, since a `@WebMvcTest` slice picks up every filter component and has no `Tracer`) answers every API request, a 401 included, with its trace id in `X-Trace-Id`, so a client can log it next to a failed call; it sits right after Boot's `ServerHttpObservationFilter` (order `HIGHEST_PRECEDENCE + 1`), the only place where the request's span is already current.

## Testing

- Naming drives the phase: `*Test` = surefire (unit, no Docker), `*IT` = failsafe (integration, Testcontainers).
- Controllers: `@WebMvcTest` + `@Import(SecurityConfig.class)` + `@MockitoBean` ports + `spring-security-test`'s `user()` post-processor.
- Persistence: none yet. The first persistence slice adds to `listo-adapter`, in test scope, `spring-boot-data-jpa-test`, `spring-boot-jdbc-test`, `spring-boot-testcontainers`, `testcontainers-postgresql` and `testcontainers-junit-jupiter`, plus a `@SpringBootConfiguration` class with `@EnableAutoConfiguration` (the module contains no Spring Boot app). Its tests are `@DataJpaTest` with a `@ServiceConnection` PostgreSQL container, schema generated from the JPA mapping (`spring.jpa.hibernate.ddl-auto=create-drop`, set locally on the test).
- Full boot: the `*IT` tests of the application modules migrate their Testcontainers database with the real `listo-schema` changelog before `ddl-auto: validate` runs.
- Bean-wiring code (`@Bean` methods) is unit-tested by calling those methods directly, so the coverage gate does not depend on Docker being available.
- ArchUnit rules are plain JUnit `@Test` methods over a static `ClassFileImporter` on purpose; do not migrate them to `@AnalyzeClasses`/`@ArchTest`. A rule whose subject matches nothing fails, so keep rules next to the code they constrain.
- Coverage gate: 70% lines per module (JaCoCo, merged unit+IT data).

## Gotchas

- **The packaged `application.yml` holds no local value and no default for a connection target**: a missing production variable stops the application at startup, and `PackagedConfigurationTest` (one per application module) fails on `localhost`, `127.0.0.1` or any `${NAME:default}` placeholder. A local value goes in `<module>/config/application.yml`, read from the working directory (the module directory for `spring-boot:run`, Surefire and Failsafe) and never packaged: the Dockerfile runtime stage copies the jar only. No module needs one today.
- The datasource is in no configuration file: it comes from Docker Compose locally, from `@ServiceConnection` in tests and from `SPRING_DATASOURCE_*` in production.
- **Each runnable module has its own `Dockerfile`, built from the repository root** (`docker build -f listo-api/Dockerfile .`): the build stage copies the whole tree, and the jar paths are globs (`*-api/target/*.jar`) so no rename rule is needed. The runtime stage runs as the unprivileged user `app` and the entrypoint sizes the JVM to the container (`-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError`). The build image stays on the runtime's JDK (Java 25): a JDK bump changes both together.
- The aggregator declares the Spotless plugin although it holds no Java: `spotless:check` from the root resolves the plugin prefix per project and fails on any project that lacks it.
- **`listo-schema` stays a test-scope dependency of the application modules only**; never add it (or `liquibase-core`) to `listo-domain`/`listo-adapter`, and never widen its scope past `test`. An application must never be able to migrate the database itself.
- **`listo-domain` has no test, so its JaCoCo check is skipped** (no execution data), not passed: it starts counting with the first domain test.
- **Five ArchUnit rules carry `.allowEmptyShould(true)` because no class matches them yet** (`controllersDependOnUseCasesNotOnTheirImplementations`, `useCasesAreImplementedByDomainServicesOnly`, `outboundPortsAreImplementedByAdaptersOnly`, both rules of `PersistenceArchitectureTest`). Remove each call as soon as a class matches its rule: with them, a rule whose package is renamed passes silently.
- **`spring-boot:run` runs with the module as working directory**, so Spring Boot's Docker Compose support looks for `compose.yaml` there and fails with "No Docker Compose file found". `spring.docker.compose.file: ../compose.yaml` points it at the root file. `lifecycle-management: start-only` keeps PostgreSQL up when an application exits, because the others share it.
- **`spring-boot:run -pl <module>` resolves sibling modules from `~/.m2`**, not from the reactor: run `./mvnw install -DskipTests -DskipITs` after changing a sibling module, or the application starts on stale jars.
- **A changeset's identity is id + author + path and its checksum is its content**: renaming a file or reformatting an applied changeset replays it or fails the migration. A migration killed halfway leaves a `DATABASECHANGELOGLOCK` row; after checking that no migration is running, `update databasechangeloglock set locked = false, lockgranted = null, lockedby = null;` releases it.
- **The application modules need `spring-boot-liquibase` in test scope**: `liquibase-core` alone never migrates the Testcontainers database the full-boot tests validate against.
- `mvnw` must stay executable on Linux CI (`git update-index --chmod=+x mvnw` if git loses the mode on Windows).
- **Production services are named `listo-api` and `listo-web`, never `api` or `web`**: every application of the server shares the `edge` network, where a service name is a DNS name, and another application already owns those two. The `ops` job of `ci.yml` fails on any other name there.
- **The proxy must know `LISTO_DOMAIN` before `listo.caddy` reaches it**: with an empty hostname the snippet breaks the whole Caddy, every other site included. The deploy workflow checks it first; the variable comes from the `infra` repository.
- **`deploy/deploy.sh` reads the registry token on stdin**, never as an argument, because arguments show in `ps`. Any command it runs that could read stdin needs `< /dev/null`.
- `listo` and `listo-web` both edit `/srv/listo/.env`: their deploy scripts take the same `/srv/listo/.deploy.lock`, and each one restarts its own service only.
- **The required check is the `ci` job, a gate over every other job**: it runs `if: always()` and fails unless each `needs` result is `success` or `skipped`. Never use `!cancelled()`, and a skipped required check passes silently. A new job goes into the gate's `needs`.
- **Dependabot ignores a PostgreSQL major in `docker-compose`**: a major cannot read the previous data directory, so that upgrade is a dump and restore.
- **An entity with an assigned id and no `@Version` makes `save()` run a SELECT before every write**: on a hot path use `Persistable` with `isNew()` or a native upsert.
- Dependabot ignores majors of `eclipse-temurin` and every update of `maven` in the Dockerfiles: the build image is bumped by hand together with the runtime JDK.
- **A domain invariant throws a `BusinessException`, never an `IllegalArgumentException`**: the latter is not mapped and answers 500.
- **Every module pom keeps `<relativePath/>` empty in its `<parent>`**: without it Maven looks for the parent at `../pom.xml`.
- GitHub Actions in `.github/workflows/` are pinned by commit SHA; when adding one, pin it the same way.
