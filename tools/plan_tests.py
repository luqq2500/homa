#!/usr/bin/env python3
"""Plan-test check: every test the plan names exists, or is waiting for a slice that is not built yet.

The plan's "Test cases" section (docs/homa-mvp-backend-development-plan.md) names each test as a camelCase sentence. A
test with that name must exist as a test method under src/test, so the plan and the tests cannot drift apart.

  * A plan test that has no test method fails, unless quality/plan-tests-pending.json lists it with the slice that builds
    its feature and a reason.
  * A pending entry fails when its slice is done (build it), when the test now exists (remove the entry), or when the
    plan no longer names it.
  * The proposed tests under "Rule gaps found by the tests" join the plan only once the features page decides, so they
    are not checked.

Usage: python3 tools/plan_tests.py
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLAN = ROOT / "docs" / "homa-mvp-backend-development-plan.md"
TESTS = ROOT / "src" / "test" / "java"
SLICES = ROOT / "quality" / "slices.json"
PENDING = ROOT / "quality" / "plan-tests-pending.json"

PLAN_ROW = re.compile(r"^\| `(\w+)\(\)` \| ([DUIA]) \|", re.M)
TEST_METHOD = re.compile(
    r"@(?:Parameterized|Arch)?Test\b[^\n]*\n(?:\s*@[^\n]*\n)*\s*(?:public |protected |private )?(?:static )?void (\w+)\(")


def plan_tests(plan_text):
    """The tests the plan's Test cases section names, as (name, layer), in order."""
    start = plan_text.index("## Test cases")
    end = plan_text.index("### Rule gaps found by the tests", start)
    return PLAN_ROW.findall(plan_text[start:end])


def tests_in(tests_dir):
    found = set()
    for path in sorted(tests_dir.rglob("*.java")):
        found.update(TEST_METHOD.findall(path.read_text(encoding="utf-8")))
    return found


def check(planned, existing, pending, done_slices):
    """Returns the failures. `pending` maps a test name to {"slice": n, "reason": text}."""
    failures = []
    names = [name for name, _ in planned]
    for name in sorted({n for n in names if names.count(n) > 1}):
        failures.append(f"{name}: named more than once in the plan")
    for name in names:
        waiting = pending.get(name)
        if name in existing and waiting:
            failures.append(f"{name}: exists now, so remove it from quality/plan-tests-pending.json")
        elif name not in existing and not waiting:
            failures.append(f"{name}: the plan names it but no test has that name")
    for name, entry in sorted(pending.items()):
        if name not in names:
            failures.append(f"{name}: pending but the plan does not name it")
        elif entry["slice"] in done_slices:
            failures.append(f"{name}: waits for slice {entry['slice']}, which is done: build it")
        if not entry.get("reason"):
            failures.append(f"{name}: a pending test needs its reason")
    return failures


def repository_check():
    """The plan, the tests and the waiting list as they stand: (planned, existing, pending, failures)."""
    planned = plan_tests(PLAN.read_text(encoding="utf-8"))
    existing = tests_in(TESTS)
    pending = {e["test"]: e for e in json.loads(PENDING.read_text(encoding="utf-8"))["pending"]}
    slices = json.loads(SLICES.read_text(encoding="utf-8"))["slices"]
    done = {s["id"] for s in slices if s["done"]}
    return planned, existing, pending, check(planned, existing, pending, done)


def main():
    planned, existing, pending, failures = repository_check()

    built = sum(1 for name, _ in planned if name in existing)
    print(f"{len(planned)} tests in the plan: {built} built, {len(pending)} waiting for a later slice.")
    if failures:
        print("\nPlan-test check FAILED:")
        for f in failures:
            print("  - " + f)
        return 1
    print("Plan-test check passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
