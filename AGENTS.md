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

- `listo-domain`: **zero compile-scope dependencies**, pure Java, no Spring, no JPA; a Maven guarantee, not just a convention. `model/`, `exception/` (`business/` holds the abstract `BusinessException` base, extending `RuntimeException`, alongside its concrete subclasses, whose `code()` is the `ErrorCode` of the contract when a client words the refusal itself; `technical/` holds `TechnicalException` the same way), `port/in/`, `port/out/`, `service/`. Domain services are plain classes, instantiated by the composition roots in the application modules. A port and its failure contract live together. `Clock`, `RandomGenerator` and the founder token are injected.
- `listo-adapter`: outbound adapters, each split by role (`properties/`, `config/`, `adapter/` for a client; `entity/`, `repository/`, `adapter/` for persistence, even where it means an `adapter.adapter` package name), depending on `listo-domain` at **compile scope**. `ArchitectureTest` checks the same boundaries again once the application is assembled. It holds the use case logging, the client that reads a recipe page (`adapter/client/`), the adapter that hands list events to Spring, and the JPA persistence, Spring Security's two WebAuthn tables included (read and deleted through `PasskeyRepositoryPort`, written by Spring Security).
- `listo-api`: Spring Boot main, `application/` (`controller/` = controllers implementing the **generated** interfaces, `mapper/` = domain<->DTO mapping, **one class per resource, never a shared mapper**, `exception/` = the `@RestControllerAdvice`), `infrastructure/config/` (security, and **one `XxxDomainConfig` per slice**), `infrastructure/auth/` (passkeys and sessions), `infrastructure/live/` (the open event streams), `infrastructure/transaction/` (the `@Transactional` wrappers of the writes and of the list and store reads, since the domain knows no transaction). Depends on `listo-adapter` at **runtime scope only**: adapters are wired into the context but invisible at compile time. The advice maps `BusinessException` -> 422 (with its `code`), `PasskeyNotFoundException` -> 404, `HouseholdMissingException` -> 403 and `TechnicalException` -> 502; the other 401/403 are left to Spring Security. The OpenAPI contract lives in this module, not at the repository root.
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
- Sibling modules are depended on through an explicit version property (`listo-domain.version` and friends), never `${project.version}`; that would silently mean the wrong thing once a module is extracted.
- Schema changes only through `listo-schema`'s Liquibase changesets (`ddl-auto: validate` will fail otherwise). New changesets are Liquibase formatted SQL files (`--liquibase formatted sql`, then `--changeset listo:003-add-index`): ids are sequential and descriptive, the author is the application name. `changelog-master.xml` stays XML (`includeAll`).

## Security

- Two authorities. `ENROLLING` gives `GET /session`, the two registration endpoints, `/logout` and, alone, `POST /enrolments/completion`; `MEMBER` everything else but the completion. Open to all: health, `POST /enrolments/preview`, `/enrolments`, `/recovery`, `/webauthn/authenticate/options`, `/login/webauthn`. `DELETE /webauthn/register/**` is denied to everyone, since Spring's deletion ignores the last passkey rule. Spring's generated pages are off and every 401 and 403 is a problem detail.
- A limited session holds an `EnrollingAuthentication` (opened by a link or a recovery code, the latter remembering the code hash). A member with `enrolled_at` null who signs in with a passkey also gets `ENROLLING`. Every authentication carries the member id. `EnrolmentSessionGuard` checks the database on every authenticated request and drops a limited session whose enrolment is over (the member got enrolled or renamed, or the recovery code changed).
- **A session opened by a passkey lives only while that passkey exists**, a completed one included: deleting the passkey that opened the current session signs it out, and a sign-in that was in flight during the deletion gets a dead session.
- A completion needs the passkey of its own session (registered or signed in with). For a link it then deletes every other passkey of the member: somebody else who opened the same link keeps nothing. In a recovery, storing the new passkey is what consumes the old code and ends the other sessions; the completion only hands out the new code.
- **Nothing in flight survives a completion or a deletion.** `RememberingRelyingParty` registers in one transaction that locks the member row and checks that the session still may register and is still stored; creation options take the same lock, and a sign-in locks its credential row. Completion and deletion end the other sessions while they hold the member lock, through `MemberSessions`: plain JDBC in the caller's transaction, since Spring Session would take a second connection from the pool.
- Sessions live in PostgreSQL (Spring Session JDBC), cookie `__Host-SESSION`, 15 minutes until enrolled, then 90 days sliding (`app.security.session-lifetime`). The browser only extends a cookie that is sent again, so `GET /session` rewrites it for a member.
- `POST /recovery` is throttled per client address (`RecoveryThrottle`, in memory, from the fifth attempt `2^(n-5)` seconds capped at 15 minutes, forgiven on success). The only other throttle is the one of the recipe import.
- CSRF is enabled with `CsrfConfigurer::spa`: the token lives in the `XSRF-TOKEN` cookie, which the client sends back in `X-XSRF-TOKEN`. An anonymous request allocates no session, the passkey request options, a successful `/enrolments` and a successful `/recovery` aside.
- Tokens, recovery codes and first names are never logged, and the username is the first name. Names go through `Names.normalize`, which refuses the invisible and the control characters (400).

## Shopping list

- **Lock order: every write to the stores, the aisles, a list, the recipes or the menu locks the household row first** (`HouseholdRepositoryPort.lock`), then reads the stores and the active list, checks the mutation id and only then touches articles and items. Articles and mutation ids are shared by every store of a household, and a completion opens the next list in parallel, so neither a store row nor a list row is enough. Any new write of this kind takes the same lock before it reads anything it will change.
- That lock must stay `FOR NO KEY UPDATE` (what Hibernate emits for `PESSIMISTIC_WRITE` on PostgreSQL): members, invitations and articles reference `household`, and `FOR UPDATE` would block their inserts (`ListConcurrencyIT` checks it with an invitation).
- A blank `storeId` is a 400 (`BlankIdentifierAdvice`): Spring would otherwise convert it to null, which means the oldest store. A blank identifier in a JSON body is a 400 too (`JsonConfig`): Jackson would read it as absent, and an absent `mealId` marks a meal.
- `GET /list` takes no lock and runs `REPEATABLE_READ`: it spans several statements, and a completion in between would otherwise answer the old list without its carried over items.
- A write that changes nothing keeps the revision.
- `recipe.mutation_id` makes `POST /recipes` safe to send again: the lookup runs under the household lock and includes removed recipes, which answer 404 `recipe-not-found`. An update never writes it.
- `list_item.quantity` stays the total. `list_item_recipe` holds the share each recipe brought to an item, `list_recipe` the recipes of a list with their portions. Withdrawing subtracts the share, never below zero; an item that reaches zero leaves, a taken item keeps its quantity and only loses the link. A quantity lowered by hand below the sum of the shares of its item lowers them to that quantity (largest remainder, a share at zero is deleted), so that a withdrawal never takes what a member added; a raise leaves them alone. A taken item that comes back through any addition drops its older shares. A recipe named again in an addition first gives back what it had brought, all in one revision and one `list-changed` event. Finishing copies the recipes of the carried items to the next list.
- `ShoppingList.recipes` and `ListItem.recipeIds` are derived from the shares when read, without the removed recipes. Renaming or removing a recipe that is on an active list bumps its revision.
- `usualQuantity` is what one tap adds. It is always 1 for pieces and packs, whatever was added last: a household never chose a default of 6 bananas. Weights and volumes keep the last quantity added, since 1 g or 1 cl means nothing.
- Additions through `/list/additions` change neither `uses` nor `usualQuantity`. Their mutation ids share `applied_mutation`, with no article.
- `list_item_recipe` cascades with its item in the database: the previous API deletes items without knowing about shares.
- A household has one active list per store. Without a `storeId`, a request works on the oldest store that is not removed: web versions installed on phones send none.
- **Removing a store only sets `removed_at`**: its lists and items stay. `HouseholdRepositoryPort.findStores` and `findStore` never return it, and it answers like a store of another household (404 `store-not-found`, or `item-not-found` for its items). A completion of one of its lists, like that of an unknown list, answers 404 `store-not-found` and never the list of another store. An item removal that points into it answers the list of the oldest store and changes nothing.
- `first` of a list looks at every list of the household, removed stores included.
- Store names are unique per household among the stores not removed, compared through `ArticleName.fold`. `store.folded_name` was backfilled in SQL by changeset 005 (`ListMigrationIT` compares it with `fold`); the adapter writes it since. The column stays nullable so that the previous API can still create a household between the migration and the restart, or after an image rollback: uniqueness is also checked by the domain on the names themselves. A rollback does not cover removed stores: the previous API ignores `removed_at`, so a removed oldest store comes back and receives writes that disappear again with the next upgrade.
- A finished list keeps the taken and forgotten items; the others move to the new list with their identifier. What is known of them only then is stored when finishing: `shopping_list.carried`, `carried_again` (those of the carried that had gone on before) and `complete_recipes` (recipes, removed ones included, whose every item left on the list was taken), and `list_item.carried`, the times a need went on, back to 0 when a taken item is added again. Lists finished before changeset 008 have the three list columns null, shown as 0. A new fact about the moved items needs its own column: it cannot be read back later.
- **The starting catalogue is the `starter_article` table**, filled by changeset 004 and copied into `article` when a household is created. Its `folded_name` is written by hand in the SQL and must equal `ArticleName.fold(name)` (`ListSchemaIT` checks it); the web app folds the same way. A new starter article needs a new changeset, which also decides whether existing households get it.

## Catalogue

- **Removing an article only sets `removed_at`**: lists, recipes and history still point at it. `findArticles` (suggestions, import recognition), `findKeptArticlesById` (usual articles) and the two lookups by name leave removed articles out; `findArticle` and `findArticlesById` return them, so that what already uses one stays writable. None of that brings it back.
- Creating an article under the folded name of a removed one brings that one back when the unit is the same (`CatalogueChanges.bringBack`), else makes a new one: names are unique among the articles not removed only.
- `removed_at` is never written by `save` (`updatable = false`): only `removeArticle` and `restoreArticle` change it, so that counting a use of a removed article does not bring it back.
- Changing the unit of an article rewrites the lines of the active lists (quantity kept between `piece` and `pack`, else `Unit.defaultQuantity`, which is also the `usualQuantity`). When the quantity is reset, the recipe shares are rescaled in the same proportion, raised or lowered, and each recipe keeps at least 1 where the quantity allows it. Recipes are untouched: their amounts are written in their own `measure`.
- A quantity sent after a change of unit, by a phone that was offline or has not read the catalogue again, is taken in the new unit: the addition carries no unit. Accepted.
- Past lists read the live article: a corrected name or aisle shows on them too. Not the unit: before it changes, `list_item.unit` and `pack_word` are filled for the lines of finished lists that have none. Those columns are `insertable = false, updatable = false`, so only that bulk update writes them.
- A rollback to an API without removal shows removed articles again, and a name held by both a removed article and a new one makes its lookup by name fail.

## Menu

- Weeks go from Monday to Sunday and days are those of `Europe/Paris`: the `ZoneId` bean of `TimeConfig`, injected beside the `Clock`, never the zone of the server. Dates before 2000 or after 2999 are refused.
- `meal.planned_at` is set by a plan and a copy, not by a stretch. Past weeks accept writes, so it is what tells whether a meal came after its week was over.
- Copying a week fills its free evenings from today on, in Europe/Paris: an evening already gone stays empty.
- A meal covers `meals` slots in a row within its week; the leftovers are not stored. No database constraint keeps two meals off a slot: the household lock and `Meal.fitsBeside` do.
- Removing a meal only sets `removed_at`, so that a late retry of its `mutationId` plans nothing again. Every reading of the repository leaves removed meals out, `hasPlanned` excepted.
- `Meal.shopping` and `Menu.unplanned` are derived at every read (`MealShoppings`), never stored, from `list_item_recipe`, `list_recipe`, the cookings and the meals, in a fixed number of queries (`MenuShoppingIT`).
- Every write that can change what a menu shows publishes `menu-changed` once: meals, any new cooking, a recipe renamed, resized or removed, a recipe joining or leaving a list (addition, withdrawal, item removed, lowered or added again once taken, unit change), a list with recipes finished, a store removed with recipes on its list. A new write of this kind does the same.
- A cooking marks the meal it names, or else the earliest uncooked meal of the recipe from Monday to today; a meal already cooked, removed or of another recipe is left alone and the cooking is still counted.

## History

- A shopping of less than 5 minutes or more than 4 hours has no duration and never makes the record.
- The reads under `/lists` and `/articles/usual` cost a number of queries that does not grow with the lists (`HistoryIT`, on 500 of them).
- A removed store has no past lists and no usual articles; the recap of one of its lists still answers, and its times still count for the record.

## Notebook

- The stickers and the streak are never stored: `Stickers` derives them from `NotebookFactsPort`, which reads a household in a fixed number of queries (`NotebookIT`, on 500 lists). Reading writes nothing.
- **An earned sticker is never lost and its date never moves**, so a fact may only be added, never rewritten or deleted (`NotebookHistoryTest` replays random histories). The one exception: a meal added in a week still running undoes its menu kept, hence `menu-kept` and `golden-menu`. A rule about a fact that a member can change needs that fact kept first.
- A finished list counts for the stickers and the streak only when something was taken (`NotebookFacts.shoppings`).
- `weekMenuDone` also needs a cooked meal still in the week; `menu-kept` and the streak do not.
- Removed recipes, stores and meals still count. A stretch keeps the former shape of the meal as a removed row with its own `mutation_id`, and dates the new one with `meal.stretched_at`: a query on `meal` that must not see it filters on `removed_at`.
- `recipe.sourced_at` is set when an update touches a recipe that has or gets a source; while it is null, a recipe with a source counts from its creation. `store.ordered_at` is the first change of its aisle order, unknown before changeset 009.
- A week is kept from the moment every meal of it is cooked, until a meal is added to it that same week; removing meals never undoes it. A meal never cooked whose recipe is removed stops counting at that moment, and a meal planned after its Sunday never counts.
- `five-weeks` and `ten-weeks` count the weeks ever closed (kept, with a list finished), so reopening the current week shortens the streak and takes no sticker back.

## Recipe import

- `POST /recipes/imports` fetches an address given by a member, so `PageFetcher` speaks HTTP over its own sockets: the JDK `HttpClient` resolves the name again when it connects. Keep these together: http and https on their default ports, no credentials, one resolution per hop, **every** resolved address checked by `PublicTargets` (IPv6 only inside `2000::/3`, special blocks excluded), the connection made to the checked address with no proxy, the certificate verified against the name of the address, redirects followed by hand (3 at most) and checked again, 5 s to connect and 10 s overall (a watchdog closes the socket), 3 MB before and after gzip, HTML only. Spaces and `|` of a link are percent encoded first.
- A page is hostile input, read after the watchdog is gone: every regular expression over it must be linear (possessive quantifiers, never two adjacent `\s*`), its JSON-LD stops at 50,000 tokens (a tree takes about 40 times the size of its text), and `RecipePageAdapter` reads 2 pages at once, a third waits 2 s then is `page-unreachable`. The deadline of the fetch is checked again between scripts.
- A refusal is always `page-unreachable` with no cause and no reason. Neither the address nor its path is logged.
- `TargetRule` and `HostResolver` are injected so that the tests reach a local server; production wires `PublicTargets` only (`RecipeClientConfig`).
- Only the JSON-LD of the page is read, and everything taken from it is reduced to plain text.
- An ingredient the household does not know gets an aisle from its catalogue, else from `CookingVocabulary`, which never recognises an article. An expression counts only at the head of the name (quantity words like `filet de` skipped), the longest wins, and one followed by `de`, `à`, `au` or `en` counts only if listed as open: in doubt, no aisle. A catalogue article shorter than that expression, or found after it, is a part or a flavour and is ignored.
- 20 imports per member per hour, in memory (`ImportThrottle`).

## Live updates

- `recipes-changed`, `menu-changed` and `catalogue-changed` carry no store, list or revision; `list-changed` carries no item: the client reads again.
- Every write that changes something publishes a `ListEvent` through `ListEventPort` inside its transaction; `ListEventRelay` maps it once after the commit (`@TransactionalEventListener`, so a rollback says nothing) and `ListStreams` offers it to the household's streams. A write that changes nothing publishes nothing. Events may arrive out of order: the revision rule of the client absorbs it, do not add ordering on the server.
- `GET /list/events` is written by hand (`ListEventsController`): the generators do not cover `text/event-stream`, so it is not a path of the contract, only its `ListEvent` schema is.
- A writer never waits for a phone: each stream has a queue of 64 drained by its own virtual thread, and a full queue closes it. A member holds at most 10 streams.
- A stream checks its session before every ping and every batch of queued messages (`SessionWatch`), so an ended session receives nothing more and is closed within 25 seconds. Streams live in memory: one API instance only.
- `ContextClosedEvent` closes the streams and refuses new ones, before the web server starts its graceful shutdown, which would otherwise wait for them. A stream blocked in a write cannot be closed: `spring.lifecycle.timeout-per-shutdown-phase` (7s) gives up on it, and Tomcat then takes 2s more to stop, which fits in the 10s Docker gives before it kills. 8s does not fit.
- `HEAD /list/events` answers 405: Tomcat discards what a HEAD writes, so such a stream would never notice its client leaving.

## Logging

- Every call to an inbound port is logged once by `UseCaseLoggingPostProcessor` (`listo-adapter`, `adapter/logging/`), which wraps each `..domain.service..` bean in a class-based proxy. Logger `com.roucoux.listo.usecase`, INFO on success, WARN without stack on failure, with the fields `useCase`, `method`, `outcome`, `durationMs` and `exception`. The failure line carries the exception class only, never its message: a domain message can hold a quantity. Do not add a log line that only repeats it. The one exception is `RegistrationService.stillOpen`, the session check of an open stream: it is declared on no inbound port, so it is not logged.
- The domain logs through `java.lang.System.Logger`, which keeps it free of dependencies; `slf4j-jdk-platform-logging` routes it to Logback in the applications. Build the message before the call: the `log(Level, String, Object...)` overload goes through `MessageFormat` and breaks on braces and quotes. The domain test run silences JUL through `src/test/resources/logging.properties`, wired by surefire.
- A stack trace is logged once, at the exit point: `ApiExceptionHandler` for a 502. A business refusal never carries a stack.
- Never log use case arguments, return values, amounts or quantities.
- Production writes ECS JSON: set `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` in the environment; local stays plain text. Micrometer Tracing over OpenTelemetry (`spring-boot-starter-opentelemetry`, sampling 1.0) puts `traceId` and `spanId` on every line. Export is off through `management.tracing.export.otlp.enabled: false` and `management.otlp.metrics.export.enabled: false`, never through `management.tracing.export.enabled: false`, which in Spring Boot 4 also removes the propagator and hides the text-format correlation prefix; `logging.expect-correlation-id: true` keeps that prefix. `TraceIdResponseFilter` (`infrastructure/tracing/` in the API module, registered by `TracingConfig` rather than as a `@Component`, since a `@WebMvcTest` slice picks up every filter component and has no `Tracer`) answers every API request, a 401 included, with its trace id in `X-Trace-Id`, so a client can log it next to a failed call; it sits right after Boot's `ServerHttpObservationFilter` (order `HIGHEST_PRECEDENCE + 1`), the only place where the request's span is already current.

## Testing

- Naming drives the phase: `*Test` = surefire (unit, no Docker), `*IT` = failsafe (integration, Testcontainers).
- Controllers: `@WebMvcTest` extending `ControllerSupport`, which imports `SecurityConfig`, the mappers and the transaction wrappers, and mocks every inbound port; its `member()`, `enrolling()` and `recovering()` post-processors build the real authentications.
- Persistence: `*IT` classes annotated `@DataJpaTest` in `listo-adapter` with a `@ServiceConnection` PostgreSQL container and the schema generated from the JPA mapping (`ddl-auto=create-drop`, set on the test), booted by `AdapterTestApplication`.
- Full boot: the `*IT` tests of the application modules migrate their Testcontainers database with the real `listo-schema` changelog before `ddl-auto: validate` runs. The flows are in `it/`, with a `SoftwareAuthenticator` so that Spring Security's real registration and assertion run; they need `webEnvironment = RANDOM_PORT`, without which the cookie settings are not applied.
- Bean-wiring code (`@Bean` methods) is unit-tested by calling those methods directly, so the coverage gate does not depend on Docker being available.
- ArchUnit rules are plain JUnit `@Test` methods over a static `ClassFileImporter` on purpose; do not migrate them to `@AnalyzeClasses`/`@ArchTest`. A rule whose subject matches nothing fails, so keep rules next to the code they constrain.
- Coverage gate: 70% lines per module (JaCoCo, merged unit+IT data).

## Gotchas

- **The packaged `application.yml` holds no local value and no default for a connection target**: a missing production variable stops the application at startup, and `PackagedConfigurationTest` (one per application module) fails on `localhost`, `127.0.0.1` or any `${NAME:default}` placeholder. A local value goes in `<module>/config/application.yml`, read from the working directory (the module directory for `spring-boot:run`, Surefire and Failsafe) and never packaged: the Dockerfile runtime stage copies the jar only. `listo-api/config/application.yml` holds the founder token and the relying party.
- The datasource is in no configuration file: it comes from Docker Compose locally, from `@ServiceConnection` in tests and from `SPRING_DATASOURCE_*` in production.
- **Each runnable module has its own `Dockerfile`, built from the repository root** (`docker build -f listo-api/Dockerfile .`): the build stage copies the whole tree, and the jar paths are globs (`*-api/target/*.jar`) so no rename rule is needed. The runtime stage runs as the unprivileged user `app` and the entrypoint sizes the JVM to the container (`-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError`). The build image stays on the runtime's JDK (Java 25): a JDK bump changes both together.
- The aggregator declares the Spotless plugin although it holds no Java: `spotless:check` from the root resolves the plugin prefix per project and fails on any project that lacks it.
- **`listo-schema` stays a test-scope dependency of the application modules only**; never add it (or `liquibase-core`) to `listo-domain`/`listo-adapter`, and never widen its scope past `test`. An application must never be able to migrate the database itself.
- **The generator does not send the `pattern` of array items through `beanValidationCore.mustache`**: it stays a whole-value `@Pattern`, so an item that only has to contain something is written `\s*\S[\s\S]*` (the steps of a recipe).
- **`ResponseBodyEmitter.send` and `complete` share one lock**: completing an emitter from another thread waits for a blocked write. Only the stream's own thread completes it; everybody else asks the stream to close.
- **Spring's test framework restarts a paused context, not a closed one**: a test that closes a context starts its own application (`ListStreamShutdownIT`).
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
- **`authenticationEntryPoint` makes `GET /webauthn/register` answer 404**: use `defaultAuthenticationEntryPointFor`.
- **Spring builds the WebAuthn filter with a no-op session strategy**: `PasskeySecurity` hands it the composite one, or a sign-in keeps the session id and the 15 minute lifetime.
- **`POST /webauthn/register/options` is served before the authorization filter** and answers an anonymous caller 400: `EnrolmentSessionGuard` answers 401 first.
- **The generator turns a schema `pattern` into `@Pattern`, which must match the whole value**, while OpenAPI means "contains": `listo-api/openapi/templates/beanValidationCore.mustache` wraps it. Compare it with the generator's own after bumping the plugin.
- **`forward-headers-strategy: framework` trusts `Forwarded`**: the proxy must strip it, with `X-Forwarded-Prefix`, `-Port` and `-Ssl`, or a client chooses the address the recovery throttle sees.
- **Changing `rp-id` breaks every passkey**: it is bound into them.
- **Sessions store Java serialized classes** (`EnrollingAuthentication`, `PasskeyAuthentication`, `RecoveryEntry`, Spring Security's): renaming, moving or upgrading one makes the stored session unreadable. `SessionStorageConfig` then treats it as absent, so everybody signs in again.
- **A failed passkey registration has no handler in Spring Security**: `EnrolmentSessionGuard` turns it into a 400 problem.
- **A request in flight on a session that another request ends can answer 500** if it then writes to it: Spring Session saves a deleted row.
- **Spring Session inserts attributes without upsert** unless `PostgreSqlJdbcIndexedSessionRepositoryCustomizer` is declared: parallel requests of one session then answer 500.
- **`csrf()` of Spring Security's test support replaces the CSRF token repository of the cached context for good**: an anonymous request then opens a session. A class that uses it with a bare `@WebMvcTest` carries `@DirtiesContext`, or `SecurityConfigTest` fails whenever it runs after it, which depends on the machine.
- **Hibernate flushes inserts before updates**: the next list cannot be inserted while the finished one still counts as active (`shopping_list_active_key`), so `ShoppingListPersistenceAdapter` saves a list with `saveAndFlush`. The same goes for the aisles and their unique position: delete, flush, insert.
- The partial unique indexes on the active list and on the folded store and article names exist only in the Liquibase changelog: the adapter tests, whose schema comes from the JPA mapping, do not have them.
- Each full-boot test class with its own mocks or properties keeps one more context and its connection pool cached, and the shared PostgreSQL refuses connections past 100: such a class may need `@DirtiesContext`.
