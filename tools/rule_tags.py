#!/usr/bin/env python3
"""Rule-tag check: every feature rule is built, and tested under its ID.

The rules come from the features page (docs/homa-mvp-features.md). Tests name the rule they prove with
`@Tag("CHANGE-5")`. The build slices in quality/slices.json say which rules each slice delivers.

  * Every rule on the features page belongs to exactly one slice, and every slice rule is on the page, so
    the plan and the features page cannot drift apart.
  * A tag that looks like a rule ID but is not on the page is a typo, and fails.
  * A slice marked "done" needs every one of its rules tagged by at least one test.
  * With --all, every rule on the page needs a tag: the gate for the finished MVP.
  * Test method names are camelCase sentences in the project's language: no underscores, no "test" prefix, acronyms
    are written as words (`rm25`, not `RM25`), and the example setup's people (Aisyah, Azman, ...) are never named.

Usage: python3 tools/rule_tags.py [--all]
"""
import json
import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FEATURES = ROOT / "docs" / "homa-mvp-features.md"
TESTS = ROOT / "src" / "test" / "java"
SLICES = ROOT / "quality" / "slices.json"

PREFIXES = "FIND|RES|CHAT|CHANGE|JOB|REPORT|RATE|SETUP|TEAM|OFFER|HANDLE|PAID"
RULE_ROW = re.compile(rf"^\| ((?:{PREFIXES})-\d+) \|", re.M)
RULE_LIKE = re.compile(r"^[A-Z]+-\d+$")
TAG = re.compile(r'@Tag\(\s*"([^"]+)"\s*\)')
RANGE = re.compile(r"^([A-Z]+)-(\d+)\.\.(\d+)$")
TEST_METHOD = re.compile(r"@(?:Parameterized)?Test\b[^\n]*\n(?:\s*@[^\n]*\n)*\s*(?:public |protected |private )?void (\w+)\(")
CAMEL_CASE = re.compile(r"^[a-z][a-zA-Z0-9]*$")
ACRONYM = re.compile(r"[A-Z]{3,}|[A-Z]{2}\d")
# The example setup's people. Tests say customer, provider and helper, so a name does not tie a test to one example.
PEOPLE = {"aisyah", "azman", "kemas", "siti", "nurul", "farid", "zainab", "mei"}
WORD = re.compile(r"[A-Z][a-z]*\d*|[a-z]+\d*")


def rules_on_page(text):
    return RULE_ROW.findall(text)


def expand(spec):
    """'SETUP-1..7' is SETUP-1 to SETUP-7; 'SETUP-9' is itself."""
    m = RANGE.match(spec)
    if not m:
        return [spec]
    prefix, first, last = m.group(1), int(m.group(2)), int(m.group(3))
    return [f"{prefix}-{n}" for n in range(first, last + 1)]


def slice_rules(entry):
    return [rule for spec in entry["rules"] for rule in expand(spec)]


def tags_in(tests_dir):
    """Every @Tag value in the tests, with the files that use it."""
    found = {}
    for path in sorted(tests_dir.rglob("*.java")):
        for tag in TAG.findall(path.read_text(encoding="utf-8")):
            found.setdefault(tag, set()).add(str(path.relative_to(tests_dir)))
    return found


def badly_named_tests(tests_dir):
    """Test methods whose names break the naming rule, as 'file: name (why)'."""
    bad = []
    for path in sorted(tests_dir.rglob("*.java")):
        for name in TEST_METHOD.findall(path.read_text(encoding="utf-8")):
            where = f"{path.relative_to(tests_dir)}: {name}"
            if not CAMEL_CASE.match(name):
                bad.append(f"{where} (not camelCase)")
            elif name.startswith("test"):
                bad.append(f"{where} (starts with \"test\": say what the rule or behaviour is)")
            elif PEOPLE & {w.lower() for w in WORD.findall(name)}:
                bad.append(f"{where} (says a person of the example setup: say customer, provider or helper)")
            elif ACRONYM.search(name):
                bad.append(f"{where} (write acronyms and amounts as words, such as Rm25)")
    return bad


def check(page_rules, slices, tags, require_all):
    """Returns (failures, per-slice coverage rows)."""
    failures = []
    on_page = set(page_rules)

    duplicated = [r for r, n in Counter(page_rules).items() if n > 1]
    for rule in duplicated:
        failures.append(f"{rule}: appears more than once on the features page")

    owners = {}
    for entry in slices:
        for rule in slice_rules(entry):
            if rule not in on_page:
                failures.append(f"slice {entry['id']}: {rule} is not a rule on the features page")
            owners.setdefault(rule, []).append(entry["id"])
    for rule in page_rules:
        found = owners.get(rule, [])
        if not found:
            failures.append(f"{rule}: belongs to no slice in quality/slices.json")
        elif len(found) > 1:
            failures.append(f"{rule}: belongs to more than one slice ({', '.join(map(str, found))})")

    for tag in sorted(tags):
        if RULE_LIKE.match(tag) and tag not in on_page:
            failures.append(f"@Tag(\"{tag}\") is not a rule on the features page ({', '.join(sorted(tags[tag]))})")

    rows = []
    for entry in slices:
        rules = slice_rules(entry)
        tagged = [r for r in rules if r in tags]
        rows.append((entry["id"], entry["name"], len(tagged), len(rules), entry["done"]))
        if entry["done"]:
            for rule in rules:
                if rule not in tags:
                    failures.append(f"slice {entry['id']} is done but {rule} has no test tagged with it")

    if require_all:
        for rule in page_rules:
            if rule not in tags:
                failures.append(f"{rule}: no test is tagged with it")
    return failures, rows


def main(require_all):
    page_rules = rules_on_page(FEATURES.read_text(encoding="utf-8"))
    slices = json.loads(SLICES.read_text(encoding="utf-8"))["slices"]
    tags = tags_in(TESTS)
    failures, rows = check(page_rules, slices, tags, require_all)
    failures += [f"test name: {name}" for name in badly_named_tests(TESTS)]

    print(f"{'slice':<6}{'name':<28}{'tagged':>8}{'rules':>7}  status")
    for slice_id, name, tagged, total, done in rows:
        print(f"{slice_id:<6}{name:<28}{tagged:>8}{total:>7}  {'done' if done else 'open'}")
    covered = sum(1 for r in page_rules if r in tags)
    print(f"\n{covered} of {len(page_rules)} rules have a tagged test.")

    if failures:
        print("\nRule-tag check FAILED:")
        for f in failures:
            print("  - " + f)
        return 1
    print("Rule-tag check passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main("--all" in sys.argv[1:]))
