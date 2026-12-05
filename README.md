# Homa

> Everyone deserves a well-cared home.

Homa is a marketplace that helps busy homeowners get their homecare chores done by local providers. This repository holds
the MVP backend.

What the MVP does is in [`docs/homa-mvp-features.md`](docs/homa-mvp-features.md) (v1.0, 81 rules). How it is built is in
[`docs/homa-mvp-backend-development-plan.md`](docs/homa-mvp-backend-development-plan.md): 7 bounded contexts, 16
integration events and 8 build slices. Both are snapshots of pages that are edited in Notion.

The earlier domain code is not on this branch. It is in git history up to `ec2fd24`, as reference only.

## Layout

```text
pom.xml                      one Maven project: Java 21, JUnit 5, AssertJ, ArchUnit, JaCoCo, PIT
src/main/java/com/homa/
  kernel/                    Money, TimeInterval (JDK only)
  ...                        one package per module the plan adds: ie, shared, app, and the seven contexts,
                             each context with domain, usecase and infra below it
src/test/java/com/homa/
  architecture/              the dependency allowlist (DependencyRules) and the ArchUnit rules that apply it
  sample/, other/            deliberately good and bad classes that prove the rules flag what they should
tools/quality_gates.py       CRAP, mutation score per layer, ratchet
tools/rule_tags.py           every rule is tested under its ID; the slices cover the features page
quality/ratchet.json         last passing mutation score per layer
quality/slices.json          the plan's build slices, with the rules each delivers
docs/                        the features and the backend development plan
```

## Running the gates

```bash
mvn verify                                       # tests, ArchUnit dependency rules, mutation floor (PIT)
python3 tools/quality_gates.py                   # CRAP < 6 per method; mutation >= 90% kernel and domain, >= 80% usecase; ratchet
python3 tools/quality_gates.py --update          # after a pass: raise the ratchet
python3 tools/rule_tags.py                       # rule tags are real; finished slices are fully tagged
python3 tools/rule_tags.py --all                 # every one of the 81 rules is tagged: the gate for the finished MVP
python3 -m unittest discover -s tools -p 'test_*.py'
```

Reports: `target/site/jacoco/` (coverage) and `target/pit-reports/` (mutation).

When a context gets its first class, add its package to PIT's `targetClasses` and `targetTests` in `pom.xml`. The gate
script fails if one is missing.

## Rules and tests

Every rule ID on the features page is tested by at least one test tagged with it, such as `@Tag("CHANGE-5")`. Test names use
the features' language in camelCase. Anything under "Not in the MVP" stays out of the code completely.

## Build slices

| Slice | Delivers | Status |
|---|---|---|
| 0 | Skeleton: Maven build, kernel, ArchUnit, PIT, CRAP gate, rule-tag check, CI | In progress: outbox, relay and health endpoint to do |
| 1 | Provider ready | Not started |
| 2 | Reserve and pay | Not started |
| 3 | Job done and paid | Not started |
| 4 | Change or cancel | Not started |
| 5 | Chat | Not started |
| 6 | Report and suspension | Not started |
| 7 | Rate Homa and compliance | Not started |
