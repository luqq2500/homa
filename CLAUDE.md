# Homa backend: how to work in this repository

The plan is the contract. [`docs/homa-mvp-backend-development-plan.md`](docs/homa-mvp-backend-development-plan.md) says which
contexts, aggregates, value objects, use cases and integration events exist, and which slice builds them. The features page
([`docs/homa-mvp-features.md`](docs/homa-mvp-features.md)) says what each of the 81 rules means. Do not add, rename or move
anything the plan names without saying so, and do not add what it does not name without declaring why.

Two skills live in the repository, in `.github/skills/`, so every contributor and every session has them:

- [`homa-backend-development-plan`](.github/skills/homa-backend-development-plan/SKILL.md): where the plan and the features
  page are, how to read them for a slice, and what to run before the slice is done.
- [`backend-module-discipline`](.github/skills/backend-module-discipline/SKILL.md): which layer owns each class (domain,
  usecase, infra, kernel, ie), the placement tests, the quality gates and the final self-check.

## Before a slice starts

1. Read the slice's row in the plan's "Build slices" table, and every section it touches: "Domain model per context",
   "Use cases per context", "Integration events", "Bounded contexts and rule ownership".
2. Read `.github/skills/backend-module-discipline/SKILL.md` (or invoke the `backend-module-discipline` skill where it is
   installed). Do its Step 0 for every class you are about to write: which layer owns it, why (the placement tests), and
   what must not be in that layer.
3. Use the plan's names for aggregates, use cases (`CheckoutStarter` → `CustomerStartCheckout`) and events. If the plan
   and the skill's examples disagree on a name, the plan wins.

## While building

- Order: domain, then usecase, then infra. Infra is written only once the ports it satisfies exist.
- A rule that an object should enforce lives in that object, never only in a usecase, controller or store.
- Simplicity first: no type, folder, event or abstraction that no rule in the slice needs. A helper class that holds no rule
  of the business does not belong in a domain.
- A domain type the plan does not name (an ID, a status, an exception) is declared in `quality/plan-additions.json` with the
  reason it is needed. `python3 tools/plan_check.py` fails otherwise.
- Anything else that goes beyond the plan or differs from it (a rule, a use case, an event field, a module, a test at
  another layer), or a plan item not built yet, is recorded with its reason in
  [`docs/homa-mvp-plan-deviations.md`](docs/homa-mvp-plan-deviations.md).
- Test names are camelCase sentences in the features' language, each tagged `@Tag("RULE-ID")` (`tools/rule_tags.py`). They say customer, provider and helper, never the example setup's names (Aisyah, Azman, Kemas Home, Siti, Nurul).
- The plan's "Test cases" section names every test. Write the test under that exact name; `python3 tools/plan_tests.py` fails
  when a plan test has no method. A test that needs a later slice waits in `quality/plan-tests-pending.json` with its reason,
  and the entry goes when the slice builds it.
- Words: a **user** signs in with Google or Apple; a user is a **customer**, a **provider**, or both. Never "owner" or "homeowner".

## Before a slice is called done

Run, and fix what fails: the skill's final self-check, then

```bash
python3 tools/plan_check.py
python3 tools/rule_tags.py
python3 tools/plan_tests.py
python3 -m unittest discover -s tools -p 'test_*.py'
mvn verify
python3 tools/quality_gates.py
```

Then set the slice's `done` in `quality/slices.json`, update the README's slice table, and push. CI runs the same gates.
