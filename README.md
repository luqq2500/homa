# Homa

Homa is a marketplace where customers reserve time-based home care from verified providers. This repo holds the whole MVP: the backend, the customer and provider app, and the Support Console.

## Sources of truth

- **[Homa MVP Features](https://app.notion.com/p/42d8436ade40812297fee81db079b576)** in Notion owns every rule, journey and Homa-set value. [`docs/homa-mvp-features.md`](docs/homa-mvp-features.md) is its copy. If they differ, Notion wins, and the copy is updated in the same change.
- **[`docs/homa-mvp-app-development-plan.md`](docs/homa-mvp-app-development-plan.md)** owns the repo layout, the plan for the backend and frontend, the slices and their order, and the open questions. It is built only on the Features page.

## Layout

| Folder | What | Builds, tests and deploys |
| --- | --- | --- |
| `backend/` | Java 21 + Spring Boot, one deployable. One package per bounded context under `com.homa`, each with `domain`, `usecase` and `infra`. | On its own (Maven) |
| `app/` | Next.js + TypeScript, static export: the customer and provider app for the web and, in a native shell (Capacitor), the iOS and Android stores. | On its own (npm) |
| `console/` | Next.js + TypeScript, static export: the Support Console. Web only, never in the store build. | On its own (npm) |
| `docs/` | The two documents above and `openapi.yaml`, the API contract. | |
| `scripts/` | Repo-wide checks (the language gate). | |

The three projects never import each other's code. Their only link is `docs/openapi.yaml`, generated from the backend controllers; the API types in `app/` and `console/` are generated from it and never edited by hand.

## Backend

Needs Java 21. Run from `backend/`.

```sh
./mvnw test       # unit tests, architecture rules and the rule-tag check. No database needed.
./mvnw verify     # everything: integration tests, PIT, CRAP, the mutation ratchet and the OpenAPI contract check
```

`verify` needs a Postgres 16: Docker (Testcontainers starts one), or point it at your own with `HOMA_TEST_DB_URL`, `HOMA_TEST_DB_USER` and `HOMA_TEST_DB_PASSWORD`. Without either, the integration tests are skipped; CI sets `HOMA_REQUIRE_DATABASE=true`, which turns a missing database into a failure.

- **Contract:** the build fails when `docs/openapi.yaml` differs from what the controllers produce. Regenerate it with `./mvnw test -Dtest=OpenApiContractTest -Dopenapi.update=true`, then regenerate the types in `app/` and `console/` (below).
- **Mutation ratchet:** a mutation score may never drop below `quality/ratchet.properties`. After a genuine improvement, `./mvnw verify -Dratchet.update=true` raises it, and the file is committed.
- **Rule tags:** every rule ID on the Features page must have a test tagged `@Tag("RES-5")`, or be listed in `src/test/resources/pending-rules.txt`. When a rule's first test lands, delete its line. The list is empty at launch.

Run it locally (a Postgres on `localhost:5432` with database, user and password `homa`, or set `HOMA_DB_URL`, `HOMA_DB_USER`, `HOMA_DB_PASSWORD`):

```sh
./mvnw package -DskipTests
HOMA_CORS_ALLOWED_ORIGINS=http://localhost:3000,http://localhost:3001 java -jar target/homa-backend-0.1.0-SNAPSHOT.jar
curl localhost:8080/health   # {"status":"UP"}
```

`HOMA_CORS_ALLOWED_ORIGINS` lists the web builds allowed to call the API from a browser. It is empty by default.

## `app/` and `console/`

Need Node 22 or later. Run from `app/` or `console/`; the scripts are the same.

```sh
npm ci
npm run dev           # development server
npm test              # unit tests, including the architecture lint rules
npm run lint
npm run typecheck
npm run api:generate  # regenerate src/types/api.ts from ../docs/openapi.yaml
npm run api:check     # fails when src/types/api.ts is out of date
NEXT_PUBLIC_API_URL=http://localhost:8080 npm run build   # static export into out/
npm run e2e           # browser journeys against out/ (the API must be running)
```

There is one build per environment: the pipeline sets `NEXT_PUBLIC_API_URL`, and a production build without it fails. Anything in the bundle is public, so it never holds a secret.

The store shell wraps `app/`'s export: `npx cap add android && npx cap sync android` (CI runs it). The native projects are generated, not committed, until Homa's store identifiers are confirmed.

## Language

Say Customer, Provider, Owner, Helper, Reservation and Protection Window, as the Features page does. Never call providers "pros"; `node scripts/check-language.mjs` fails on it (tests: `node --test "scripts/*.test.mjs"`). "Booking" names only the action of booking a reservation.

## Pipelines

Each project has its own GitHub Actions workflow, triggered by the paths it owns: `backend.yml`, `app.yml`, `console.yml`. `language.yml` runs the language gate, and `smoke.yml` starts the backend on Postgres, serves both web builds and checks in a browser that each reaches `/health`.

## Not set up yet

These need the founder, and the plan lists them under Phase 0 and Phase 9: the AWS test and production environments, the vendor test accounts (Stripe Connect, innov8tif, SMS, Firebase Cloud Messaging, Amazon SES), the designs for slices 1 to 3, and Homa's store identifiers for the native shell.
