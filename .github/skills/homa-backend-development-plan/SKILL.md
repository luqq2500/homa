---
name: "homa-backend-development-plan"
description: "The Homa MVP backend development plan and features page. Use before starting, building, reviewing or finishing any build slice, and whenever a context, aggregate, value object, use case, integration event or rule is created, renamed or moved."
---

# Homa MVP backend development plan

The plan is the contract for what is built. It is not copied here: the files below are the single source of truth, and
the checks read them, so a second copy would drift.

| File | What it says |
| --- | --- |
| [`docs/homa-mvp-backend-development-plan.md`](../../../docs/homa-mvp-backend-development-plan.md) | The 7 bounded contexts and who owns each rule, the 16 integration events, each context's domain model, the use cases, the 8 build slices and their exit checks, and the quality gates |
| [`docs/homa-mvp-features.md`](../../../docs/homa-mvp-features.md) | The 81 rules (FIND, RES, CHANGE, HANDLE, JOB, PAID, REPORT, SETUP, TEAM, OFFER, CHAT, RATE) and the language they are written in |
| [`quality/slices.json`](../../../quality/slices.json) | Which rules each slice delivers, and which slices are done |
| [`quality/plan-tests-pending.json`](../../../quality/plan-tests-pending.json) | The plan's tests that wait for a later slice, each with its slice and reason |
| [`quality/plan-additions.json`](../../../quality/plan-additions.json) | The domain types the plan does not name, each with the reason it is needed |

Both docs are snapshots of pages that are edited in Notion. If they and Notion disagree, ask before building.

## Before a slice starts

1. Find the slice in the plan's "Build slices" table. Note its contexts, its rules and its exit check.
2. Read the sections it touches: "Bounded contexts and rule ownership", "Integration events", "Domain model per
   context", "Use cases per context".
3. Apply the `backend-module-discipline` skill (the sibling folder) to every class before writing it: which layer owns
   it, why, and what must not be in that layer.
4. Read the plan's "Test cases" section for the slice's rules. Each test is written under the exact name the plan gives it,
   with the rule IDs it proves as `@Tag`s. `python3 tools/plan_tests.py` fails when a plan test has no method. When a slice
   builds a waiting test, delete its entry from `quality/plan-tests-pending.json`.
5. Use the plan's names. Where the plan names a use case (`CheckoutStarter` → `CustomerStartCheckout`,
   `ReservationEndedIEHandler` → `ExecuteMoneyOutcome`), that is its name. If the plan and a skill example disagree on a
   name, the plan wins.

## What the plan does not name

An ID, a status or an exception that the plan does not spell out may be added to a domain, but only when it is declared
in `quality/plan-additions.json` with the reason it is needed. A helper class that holds no rule of the business does not
belong in a domain at all. `python3 tools/plan_check.py` fails on a context, an integration event or a domain type the
plan does not name and the file does not declare.

## Before a slice is called done

```bash
python3 tools/plan_check.py
python3 tools/rule_tags.py
python3 tools/plan_tests.py
python3 -m unittest discover -s tools -p 'test_*.py'
mvn verify
python3 tools/quality_gates.py
```

Then set the slice's `done` in `quality/slices.json`, update the README's slice table, and push. CI runs the same gates.
