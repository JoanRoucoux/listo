# Listo

Listo: Spring Boot backend in hexagonal architecture with these modules: **api, domain, adapter, schema**.

There is no parent pom: the root `pom.xml` only aggregates, and every module is a standalone Maven project parented by `spring-boot-starter-parent`. A module can be moved to its own repository as-is.

## Stack

| Tool                                     | Role                                                        |
| ---------------------------------------- | ----------------------------------------------------------- |
| Spring Boot 4.2 / Java 25                | Application framework, Maven modules with wrapper           |
| openapi-generator (contract-first)       | `listo-api/openapi/openapi.yaml` -> interfaces + DTOs  |
| Spring Security (OAuth2 resource server) | Stateless JWT validation                                    |
| JWT audience, scope authorization        | Audience checked; endpoints protected per scope             |
| RestClient                               | External API client adapter (timeouts via properties)       |
| Micrometer Tracing + ECS JSON            | One log line per use case, trace ids; `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` in production |
| Spring Data JPA + PostgreSQL             | Persistence adapter                                         |
| Liquibase (`listo-schema`)         | Versioned changelogs, applied out-of-band; never by an app |
| Testcontainers, WireMock, ArchUnit       | Integration tests, client tests, architecture enforcement   |
| Cucumber                                 | Business-scenario acceptance tests, over real HTTP          |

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

Without an identity provider, run the API with authentication disabled: `./mvnw spring-boot:test-run -pl listo-api`.

The packaged `application.yml` holds no local value, so an application fails at startup when production leaves a variable unset. Production sets:

- `JWT_ISSUER_URI`, `JWT_AUDIENCE` and `MARKET_DATA_BASE_URL`
- `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`

Local values live in each module's `config/application.yml`, read from the working directory and never packaged.

## Project structure

```
pom.xml                    Aggregator only: <modules>, no inheritance
listo-domain/        model/, exception/ (business/ holds BusinessException + its subclasses,
                           technical/ holds TechnicalException + its), port/in/ (use cases),
                           port/out/ (external providers, repositories), service/ (plain Java,
                           ZERO dependencies: a Maven guarantee, not just a convention)
listo-adapter/       client/ (properties/, config/, adapter/), persistence/ where applicable;
                           depends on listo-domain
listo-api/           Spring Boot application: REST exposition
|-- openapi/openapi.yaml   The REST contract (source of truth, edited first)
|-- application/           controller/ (implements the generated interfaces), mapper/ (domain<->DTO,
|                          one class per resource), exception/ (@RestControllerAdvice)
|-- infrastructure/        config/ (SecurityConfig, one XxxDomainConfig per slice)
`-- generated/             openapi build output (never edited, never committed)
listo-schema/        Liquibase changelogs (db/changelog/): owns the schema, no Java code
```

Dependency rules: `listo-domain` depends on nothing but the JDK (a Maven guarantee); `listo-adapter` implements the domain's outbound ports and reaches the domain only through its ports, model and exceptions (ArchUnit); the applications depend on `listo-adapter` at **runtime scope only**, so none can reach adapter internals even by accident. Errors map by family in the `@RestControllerAdvice`: `BusinessException` -> 422, `TechnicalException` -> 502; authentication and authorization (401/403) are handled by Spring Security.

`listo-schema` is applied out-of-band (ops or pipeline, `liquibase:update`); a running application **never** migrates the database itself. The application modules depend on it at **test scope only**, so their integration tests can migrate their own throwaway Testcontainers database with the real changelog.

The demo features are reference implementations of a full hexagonal slice; use them as the model for your own, then replace them.

## Contract-first workflow

1. Edit `listo-api/openapi/openapi.yaml` (the contract comes first).
2. `./mvnw compile` regenerates the interfaces and DTOs (`com.roucoux.listo.generated.*`: build output, never edited).
3. Implement the new interface methods in a controller, mapping DTOs to the domain through the inbound ports.

## Testing

- **Unit tests** (`*Test`, surefire): domain services with plain JUnit/Mockito, controllers with `@WebMvcTest` + `jwt()`, external clients against WireMock.
- **Integration tests** (`*IT`, failsafe): full application boot with `@SpringBootTest`, and Testcontainers PostgreSQL wherever a database is involved.
- **Business scenarios** (`CucumberIT`, failsafe): `.feature` files under `listo-api/src/test/resources/features/` run over real HTTP through the full Spring context; `quote.feature` is the reference scenario for adding your own.
- **Architecture**: the hexagonal rules, checked on every build.
- **Coverage**: JaCoCo gate at 70% lines per module.

## Quality and conventions

- Formatting: Spotless with palantir-java-format: `./mvnw spotless:apply` / `spotless:check`. A [lefthook](https://lefthook.dev) pre-commit hook runs `spotless:apply` and re-stages the result automatically (`lefthook install` once after cloning).
- Commits follow [Conventional Commits](https://www.conventionalcommits.org).
- Schema changes only through `listo-schema`'s Liquibase changelogs, applied out-of-band (`ddl-auto: validate`; never by an application).

<sub>Generated from [java-starter](https://github.com/JoanRoucoux/java-starter).</sub>
