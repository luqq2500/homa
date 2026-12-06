# Homa

Homa helps busy customers get their homecare chores done by local providers. This repo builds the MVP.

The rules are in [`docs/homa-mvp-features.md`](docs/homa-mvp-features.md) (a copy of the Features page in Notion, which wins if they differ). How we build them is in [`docs/homa-mvp-app-development-plan.md`](docs/homa-mvp-app-development-plan.md).

## Layout

| Folder | What | Status |
| --- | --- | --- |
| `backend/` | Java + Spring (Maven), one deployable, one package root per bounded context | Phase 0 started |
| `app/` | Next.js + TypeScript, customer and provider app (web + stores) | Not started |
| `console/` | Next.js + TypeScript, Support Console (web only) | Not started |
| `docs/` | Features, plan, and the API contract `openapi.yaml` | |
| `scripts/` | Checks shared by the folders above | |

`backend/`, `app/` and `console/` build, test and deploy on their own. The only link between them is `docs/openapi.yaml`.

## Backend

Run from `backend/` (Java 21, Maven 3.9):

```sh
mvn verify                    # tests, architecture rules, rule-tag check, coverage
mvn verify -Pquality          # + mutation gates (kernel and domain 90%, use cases 80%)
java scripts/CrapCheck.java target/site/jacoco/jacoco.xml 6   # CRAP gate, after mvn verify
../scripts/check-language.sh  # never "pros"
```

Every test carries the ID of the rule it proves: `@Tag("RES-26")`. A tag that names no rule on the Features page fails the build. To list rules that still have no test, or fail on them, add `-Dhoma.rules.requireAll=true`.
