# Listo

Listo, shared grocery lists for a household, one per store, followed live by its members (Server-Sent Events), with their recipes, imported from a link and put on a list, planned on a week menu, their past lists and a shared sticker book: Spring Boot backend in hexagonal architecture with these modules: **api, domain, adapter, schema**.

There is no parent pom: the root `pom.xml` only aggregates, and every module is a standalone Maven project parented by `spring-boot-starter-parent`. A module can be moved to its own repository as-is.

## Stack

| Tool                                     | Role                                                        |
| ---------------------------------------- | ----------------------------------------------------------- |
| Spring Boot 4.2 / Java 25                | Application framework, Maven modules with wrapper           |
| openapi-generator (contract-first)       | `listo-api/openapi/openapi.yaml` -> interfaces + DTOs  |
| Spring Security                          | Passkeys (WebAuthn) with a recovery code, sessions in PostgreSQL |
| Micrometer Tracing + ECS JSON            | One log line per use case, trace ids; `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` in production |
| Spring Data JPA + PostgreSQL             | Persistence adapter                                         |
| Liquibase (`listo-schema`)         | Versioned changelogs, applied out-of-band; never by an app |
| Testcontainers, ArchUnit                 | Integration tests, architecture enforcement                 |

## Getting started

Prerequisites: **JDK 25** and **Docker**. Maven comes with the wrapper (`./mvnw`, `mvnw.cmd` on Windows cmd).

```bash
./mvnw verify                                        # build + unit/integration tests + architecture + coverage
./mvnw spring-boot:run -pl listo-api           # starts the API on :8080
```

The database schema is applied separately, and only when it changes:

```bash
docker compose up -d --wait                          # starts PostgreSQL and applies the schema (compose.yaml)
```

`spring-boot:run` starts the same stack when it is down. After adding a changeset, `docker compose up -d --build schema` or `./mvnw liquibase:update -pl listo-schema` applies it. Starting or restarting an application never touches the schema.

Each runnable module has its own image, built from the repository root: `docker build -f listo-api/Dockerfile .`.

There is no password: the founder link creates the first member and its passkey, invitations bring the others in. Locally, with the web app on `:4200`, open `http://localhost:4200/i#local-founder-token`.

Merging to `main` deploys to `https://listo.joanroucoux.fr`: images on GHCR, migration, API, then a dated release (`.github/workflows/deploy.yml`, `compose.prod.yaml`, `deploy/deploy.sh`, `listo.caddy`). The server's `/srv/listo/.env` holds `LISTO_DOMAIN`, `POSTGRES_PASSWORD`, `LISTO_FOUNDER_TOKEN` (the first member enters at `/i#<token>`), `TAG` and `WEB_TAG`; the last two are rewritten by each deploy.

The packaged `application.yml` holds no local value, so an application fails at startup when a variable is unset. Local runs take the datasource from Docker Compose.

## Project structure

```
pom.xml                    Aggregator only: <modules>, no inheritance
listo-domain/        model/, exception/ (business/ holds BusinessException + its subclasses,
                           technical/ holds TechnicalException + its), port/in/ (use cases),
                           port/out/ (repositories), service/ (plain Java,
                           ZERO dependencies: a Maven guarantee, not just a convention)
listo-adapter/       outbound adapters (use case logging, JPA persistence, recipe page client); depends on listo-domain
listo-api/           Spring Boot application: REST exposition
|-- openapi/openapi.yaml   The REST contract (source of truth, edited first)
|-- application/           controller/ (implements the generated interfaces), mapper/ (domain<->DTO,
|                          one class per resource), exception/ (@RestControllerAdvice)
|-- infrastructure/        config/ (SecurityConfig, one XxxDomainConfig per slice), auth/, transaction/
`-- generated/             openapi build output (never edited, never committed)
listo-schema/        Liquibase changelogs (db/changelog/): owns the schema, no Java code
```

Dependency rules: `listo-domain` depends on nothing but the JDK (a Maven guarantee); `listo-adapter` implements the domain's outbound ports and reaches the domain only through its ports, model and exceptions (ArchUnit); the applications depend on `listo-adapter` at **runtime scope only**, so none can reach adapter internals even by accident. Errors map by family in the `@RestControllerAdvice`: `BusinessException` -> 422, `TechnicalException` -> 502; authentication and authorization (401/403) are handled by Spring Security.

`listo-schema` is applied out-of-band (ops or pipeline, `liquibase:update`); a running application **never** migrates the database itself. The application modules depend on it at **test scope only**, so their integration tests can migrate their own throwaway Testcontainers database with the real changelog.

## Contract-first workflow

1. Edit `listo-api/openapi/openapi.yaml` (the contract comes first).
2. `./mvnw compile` regenerates the interfaces and DTOs (`com.roucoux.listo.generated.*`: build output, never edited).
3. Implement the new interface methods in a controller, mapping DTOs to the domain through the inbound ports.

## Testing

- **Unit tests** (`*Test`, surefire): plain JUnit/Mockito, controllers and security with `@WebMvcTest`.
- **Integration tests** (`*IT`, failsafe): full application boot with `@SpringBootTest` against a Testcontainers PostgreSQL.
- **Architecture**: the hexagonal rules, checked on every build.
- **Coverage**: JaCoCo gate at 70% lines per module.

## Quality and conventions

- Formatting: Spotless with palantir-java-format: `./mvnw spotless:apply` / `spotless:check`. A [lefthook](https://lefthook.dev) pre-commit hook runs `spotless:apply` and re-stages the result automatically (`lefthook install` once after cloning).
- Commits follow [Conventional Commits](https://www.conventionalcommits.org).
- Schema changes only through `listo-schema`'s Liquibase changelogs, applied out-of-band (`ddl-auto: validate`; never by an application).

<sub>Generated from [java-starter](https://github.com/JoanRoucoux/java-starter).</sub>
