#!/usr/bin/env python3
"""Plan check: what is built must be what the backend development plan says to build.

The plan (docs/homa-mvp-backend-development-plan.md) names the contexts, the integration events and, for each
context, the aggregates and value objects of its domain. This check holds the code to it:

  * Every package under com.homa is a bounded context from the plan's table, or kernel, ie, shared or app.
  * Every integration event in ie/events is one of the plan's 16.
  * Every type in a context's domain/ is named in the plan, or is declared in quality/plan-additions.json with a
    reason. An ID, a status or an exception the plan does not spell out is fine, but it is written down and
    reviewed, never slipped in. A utility class such as `Texts` or `Words` has no reason that would pass.
  * An addition that no longer exists, or that the plan now names, is removed from the file, so it stays honest.

Run it before a slice starts, to read what the plan says it needs, and before it is called done.

Usage: python3 tools/plan_check.py
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLAN = ROOT / "docs" / "homa-mvp-backend-development-plan.md"
ADDITIONS = ROOT / "quality" / "plan-additions.json"
SOURCE = ROOT / "src" / "main" / "java" / "com" / "homa"

NOT_CONTEXTS = {"kernel", "ie", "shared", "app"}
CONTEXT_ROW = re.compile(r"^\| [A-Z][a-z]+ \| `com\.homa\.([a-z]+)` \|", re.M)
EVENT_NAME = re.compile(r"`(\w+IE)`")
MINIMUM_REASON = 25


def contexts_in_plan(plan):
    return set(CONTEXT_ROW.findall(plan))


def events_in_plan(plan):
    return set(EVENT_NAME.findall(plan))


def named_in_plan(plan, name):
    return re.search(rf"\b{re.escape(name)}\b", plan) is not None


def domain_types(source, context):
    folder = source / context / "domain"
    return sorted(f.stem for f in folder.rglob("*.java")) if folder.is_dir() else []


def check(plan, additions, source):
    """Every way the code departs from the plan, as sentences."""
    problems = []
    contexts = contexts_in_plan(plan)

    for folder in sorted(p.name for p in source.iterdir() if p.is_dir()):
        if folder not in contexts and folder not in NOT_CONTEXTS:
            problems.append(f"com.homa.{folder} is not a context in the plan, nor kernel, ie, shared or app")

    events = source / "ie" / "events"
    for event in sorted(f.stem for f in events.glob("*.java")) if events.is_dir() else []:
        if event not in events_in_plan(plan):
            problems.append(f"ie/events/{event} is not one of the plan's integration events")

    declared = additions.get("additions", {})
    built = {p.name for p in source.iterdir() if p.is_dir()}
    for context in sorted((built | set(declared)) & contexts):
        types = domain_types(source, context)
        reasons = declared.get(context, {})
        for name in types:
            if named_in_plan(plan, name):
                if name in reasons:
                    problems.append(f"{context}.domain.{name} is named in the plan now; remove it from plan-additions.json")
            elif name not in reasons:
                problems.append(
                    f"{context}.domain.{name} is not in the plan. Remove it, or declare it in quality/plan-additions.json"
                    " with the reason it is needed")
            elif len(reasons[name].strip()) < MINIMUM_REASON:
                problems.append(f"{context}.domain.{name}: the reason in plan-additions.json is too short to be one")
        for name in sorted(set(reasons) - set(types)):
            problems.append(f"{context}.domain.{name} is declared in plan-additions.json but does not exist; remove it")

    for context in sorted(set(declared) - contexts):
        problems.append(f"plan-additions.json names {context}, which is not a context in the plan")
    return problems


def main():
    plan = PLAN.read_text(encoding="utf-8")
    additions = json.loads(ADDITIONS.read_text(encoding="utf-8"))
    problems = check(plan, additions, SOURCE)
    if problems:
        print("Plan check FAILED:")
        for problem in problems:
            print(f"  - {problem}")
        return 1
    count = sum(len(v) for v in additions.get("additions", {}).values())
    print(f"Plan check passed: contexts, integration events and domain types follow the plan ({count} declared additions).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
