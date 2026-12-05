"""Tests for the quality tools. Run: python3 -m unittest discover -s tools -p 'test_*.py'"""
import json
import tempfile
import unittest
from pathlib import Path

import plan_check
import plan_tests
import quality_gates
import rule_tags


def slice_of(slice_id, rules, done=False):
    return {"id": slice_id, "name": f"slice {slice_id}", "rules": rules, "done": done}


class ExpandTest(unittest.TestCase):
    def test_a_range_expands_to_every_rule_in_it(self):
        self.assertEqual(rule_tags.expand("SETUP-1..3"), ["SETUP-1", "SETUP-2", "SETUP-3"])

    def test_a_single_rule_is_itself(self):
        self.assertEqual(rule_tags.expand("SETUP-9"), ["SETUP-9"])

    def test_a_range_of_one_is_that_rule(self):
        self.assertEqual(rule_tags.expand("HANDLE-5..5"), ["HANDLE-5"])


class TestNamesTest(unittest.TestCase):
    def names_in(self, source):
        with tempfile.TemporaryDirectory() as folder:
            tests = Path(folder)
            (tests / "ExampleTest.java").write_text(source, encoding="utf-8")
            return rule_tags.badly_named_tests(tests)

    def test_a_camel_case_sentence_is_fine(self):
        source = '@Test\n@Tag("SETUP-1")\nvoid aPersonVerifiesWithTheirMyKadAndOpensAProvider() {}\n'
        self.assertEqual(self.names_in(source), [])

    def test_an_article_before_a_word_is_not_an_acronym(self):
        self.assertEqual(self.names_in("@Test\nvoid anEventIsNewTheFirstTimeAConsumerSeesIt() {}\n"), [])

    def test_an_underscore_is_not_camel_case(self):
        bad = self.names_in("@Test\nvoid a_person_is_verified() {}\n")
        self.assertEqual(len(bad), 1)
        self.assertIn("not camelCase", bad[0])

    def test_a_name_that_starts_with_test_is_refused(self):
        bad = self.names_in("@Test\nvoid testVerification() {}\n")
        self.assertEqual(len(bad), 1)
        self.assertIn("starts with", bad[0])

    def test_an_acronym_or_an_amount_in_capitals_is_refused(self):
        self.assertEqual(len(self.names_in("@Test\nvoid showsRM25PerHour() {}\n")), 1)
        self.assertEqual(len(self.names_in("@Test\nvoid readsTheJSONBody() {}\n")), 1)

    def test_a_name_that_starts_with_a_capital_is_refused(self):
        self.assertEqual(len(self.names_in("@Test\nvoid Verified() {}\n")), 1)

    def test_a_person_of_the_example_setup_is_refused(self):
        bad = self.names_in("@Test\nvoid aisyahRegisters() {}\n")
        self.assertEqual(len(bad), 1)
        self.assertIn("say customer, provider or helper", bad[0])
        self.assertEqual(len(self.names_in("@Test\nvoid theProviderIsKemasHome() {}\n")), 1)

    def test_a_method_that_is_not_a_test_is_left_alone(self):
        self.assertEqual(self.names_in("void helper_with_underscores() {}\n"), [])

    def test_the_real_tests_follow_the_rule(self):
        self.assertEqual(rule_tags.badly_named_tests(rule_tags.TESTS), [])


class PageTest(unittest.TestCase):
    def test_rules_are_the_ids_that_start_a_table_row(self):
        page = (
            "| ID | Rule |\n"
            "| FIND-1 | A customer finds a provider. |\n"
            "| RES-2 | See FIND-1 in a sentence. |\n"
            "Some text FIND-9 | not a row\n"
        )
        self.assertEqual(rule_tags.rules_on_page(page), ["FIND-1", "RES-2"])

    def test_the_real_features_page_has_eighty_one_rules(self):
        rules = rule_tags.rules_on_page(rule_tags.FEATURES.read_text(encoding="utf-8"))
        self.assertEqual(len(rules), 81)
        self.assertEqual(len(set(rules)), 81)

    def test_the_real_slices_cover_the_real_page_exactly(self):
        rules = rule_tags.rules_on_page(rule_tags.FEATURES.read_text(encoding="utf-8"))
        slices = json.loads(rule_tags.SLICES.read_text(encoding="utf-8"))["slices"]
        # Whether a slice is finished does not matter here, only which rules each one owns.
        planned = [dict(entry, done=False) for entry in slices]
        failures, _ = rule_tags.check(rules, planned, {}, require_all=False)
        self.assertEqual(failures, [])


class TagsInTest(unittest.TestCase):
    def test_tags_are_read_from_every_java_test_with_the_files_using_them(self):
        with tempfile.TemporaryDirectory() as tmp:
            tests = Path(tmp)
            (tests / "a").mkdir()
            (tests / "a" / "OneTest.java").write_text('@Tag("CHANGE-5")\n@Tag( "PAID-3" )\nvoid x() {}\n')
            (tests / "TwoTest.java").write_text('@Tag("CHANGE-5") void y() {}\n// not a tag: Tag("RES-1")\n')
            found = rule_tags.tags_in(tests)
        self.assertEqual(found["CHANGE-5"], {"a/OneTest.java", "TwoTest.java"})
        self.assertEqual(found["PAID-3"], {"a/OneTest.java"})
        self.assertNotIn("RES-1", found)


class CheckTest(unittest.TestCase):
    PAGE = ["FIND-1", "FIND-2", "RES-1"]

    def failures(self, slices, tags=None, require_all=False, page=None):
        return rule_tags.check(page or self.PAGE, slices, tags or {}, require_all)[0]

    def test_slices_that_cover_the_page_once_each_pass(self):
        self.assertEqual(self.failures([slice_of(1, ["FIND-1..2"]), slice_of(2, ["RES-1"])]), [])

    def test_a_rule_in_no_slice_fails(self):
        self.assertIn("RES-1: belongs to no slice in quality/slices.json", self.failures([slice_of(1, ["FIND-1..2"])]))

    def test_a_rule_in_two_slices_fails(self):
        failures = self.failures([slice_of(1, ["FIND-1..2", "RES-1"]), slice_of(2, ["RES-1"])])
        self.assertIn("RES-1: belongs to more than one slice (1, 2)", failures)

    def test_a_slice_rule_that_is_not_on_the_page_fails(self):
        failures = self.failures([slice_of(1, ["FIND-1..2", "RES-1", "RES-2"])])
        self.assertIn("slice 1: RES-2 is not a rule on the features page", failures)

    def test_a_rule_listed_twice_on_the_page_fails(self):
        failures = self.failures([slice_of(1, ["FIND-1..2", "RES-1"])], page=self.PAGE + ["RES-1"])
        self.assertIn("RES-1: appears more than once on the features page", failures)

    def test_a_tag_that_looks_like_a_rule_but_is_not_on_the_page_fails(self):
        slices = [slice_of(1, ["FIND-1..2", "RES-1"])]
        failures = self.failures(slices, tags={"RES-99": {"XTest.java"}})
        self.assertEqual(failures, ['@Tag("RES-99") is not a rule on the features page (XTest.java)'])

    def test_a_stale_tag_from_an_old_prefix_fails_too(self):
        slices = [slice_of(1, ["FIND-1..2", "RES-1"])]
        failures = self.failures(slices, tags={"BOOK-3": {"XTest.java"}})
        self.assertEqual(failures, ['@Tag("BOOK-3") is not a rule on the features page (XTest.java)'])

    def test_other_tags_are_left_alone(self):
        slices = [slice_of(1, ["FIND-1..2", "RES-1"])]
        self.assertEqual(self.failures(slices, tags={"Compliance": {"XTest.java"}, "slow": {"YTest.java"}}), [])

    def test_a_done_slice_needs_every_one_of_its_rules_tagged(self):
        slices = [slice_of(1, ["FIND-1..2"], done=True), slice_of(2, ["RES-1"])]
        failures = self.failures(slices, tags={"FIND-1": {"T.java"}})
        self.assertEqual(failures, ["slice 1 is done but FIND-2 has no test tagged with it"])

    def test_an_open_slice_may_have_untagged_rules(self):
        self.assertEqual(self.failures([slice_of(1, ["FIND-1..2"]), slice_of(2, ["RES-1"])]), [])

    def test_all_needs_every_rule_on_the_page_tagged(self):
        slices = [slice_of(1, ["FIND-1..2"]), slice_of(2, ["RES-1"])]
        failures = self.failures(slices, tags={"FIND-1": {"T.java"}}, require_all=True)
        self.assertEqual(failures, ["FIND-2: no test is tagged with it", "RES-1: no test is tagged with it"])

    def test_coverage_rows_count_the_tagged_rules_per_slice(self):
        slices = [slice_of(1, ["FIND-1..2"], done=False), slice_of(2, ["RES-1"], done=True)]
        _, rows = rule_tags.check(self.PAGE, slices, {"FIND-1": {"T.java"}, "RES-1": {"T.java"}}, False)
        self.assertEqual(rows, [(1, "slice 1", 1, 2, False), (2, "slice 2", 1, 1, True)])


class QualityGatesTest(unittest.TestCase):
    def test_a_class_belongs_to_its_module_or_its_contexts_layer(self):
        self.assertEqual(quality_gates.layer_of("com/homa/kernel/Money"), "kernel")
        self.assertEqual(quality_gates.layer_of("com.homa.kernel.Money$1"), "kernel")
        self.assertEqual(quality_gates.layer_of("com/homa/reservation/domain/Reservation"), "reservation.domain")
        self.assertEqual(quality_gates.layer_of("com.homa.reservation.usecase.port.in.Starter"), "reservation.usecase")
        self.assertEqual(quality_gates.layer_of("com.homa.reservation.infra.persistent.Repo"), "reservation.infra")
        self.assertEqual(quality_gates.layer_of("com.homa.shared.push.Push"), "shared")

    def test_a_layer_is_mutated_when_pit_targets_it_or_its_whole_module(self):
        self.assertTrue(quality_gates.in_pit_targets("kernel", {"kernel"}))
        self.assertTrue(quality_gates.in_pit_targets("provider.domain", {"provider.domain"}))
        self.assertTrue(quality_gates.in_pit_targets("provider.usecase", {"provider"}))

    def test_a_layer_pit_does_not_target_is_not_mutated(self):
        self.assertFalse(quality_gates.in_pit_targets("provider.usecase", {"provider.domain"}))
        self.assertFalse(quality_gates.in_pit_targets("payment.domain", {"provider"}))

    def test_thresholds_are_ninety_for_kernel_and_domain_and_eighty_for_usecase(self):
        self.assertEqual(quality_gates.threshold_of("kernel"), 90.0)
        self.assertEqual(quality_gates.threshold_of("reservation.domain"), 90.0)
        self.assertEqual(quality_gates.threshold_of("reservation.usecase"), 80.0)

    def test_infra_shared_app_and_ie_have_no_mutation_gate(self):
        for layer in ("reservation.infra", "shared", "app", "ie"):
            self.assertIsNone(quality_gates.threshold_of(layer))

    def test_crap_is_the_complexity_when_fully_covered_and_grows_when_not(self):
        self.assertEqual(quality_gates.crap(3, 1.0), 3)
        self.assertEqual(quality_gates.crap(3, 0.0), 3 ** 2 + 3)
        self.assertLess(quality_gates.crap(5, 1.0), quality_gates.CRAP_LIMIT)
        self.assertGreaterEqual(quality_gates.crap(6, 1.0), quality_gates.CRAP_LIMIT)


PLAN = """
| Context | Package | Kind |
| --- | --- | --- |
| Reservation | `com.homa.reservation` | Core |
| Payment | `com.homa.payment` | Supporting |
**Checkout** and **Reservation** are aggregates. Events: `CheckoutStartedIE`, `PaymentConfirmedIE`.
"""


class PlanCheckTest(unittest.TestCase):
    def problems(self, files, additions=None):
        with tempfile.TemporaryDirectory() as folder:
            source = Path(folder)
            for name in files:
                path = source / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("class X {}", encoding="utf-8")
            declared = {"additions": additions or {}}
            return plan_check.check(PLAN, declared, source)

    def test_types_the_plan_names_are_fine(self):
        files = ["reservation/domain/Checkout.java", "reservation/domain/Reservation.java", "kernel/Money.java",
                 "ie/events/CheckoutStartedIE.java"]
        self.assertEqual(self.problems(files), [])

    def test_a_utility_class_the_plan_never_names_is_refused(self):
        bad = self.problems(["reservation/domain/Texts.java"])
        self.assertEqual(len(bad), 1)
        self.assertIn("reservation.domain.Texts is not in the plan", bad[0])

    def test_a_type_declared_with_a_reason_is_fine(self):
        reason = "RES-3: names the one customer a checkout belongs to."
        files = ["reservation/domain/CustomerId.java"]
        self.assertEqual(self.problems(files, {"reservation": {"CustomerId": reason}}), [])

    def test_a_reason_too_short_to_be_one_is_refused(self):
        bad = self.problems(["reservation/domain/Words.java"], {"reservation": {"Words": "helper"}})
        self.assertEqual(len(bad), 1)
        self.assertIn("too short", bad[0])

    def test_a_declaration_for_a_type_that_is_gone_is_refused(self):
        reason = "RES-3: names the one customer a checkout belongs to."
        bad = self.problems([], {"reservation": {"CustomerId": reason}})
        self.assertEqual(len(bad), 1)
        self.assertIn("does not exist", bad[0])

    def test_a_declaration_for_a_type_the_plan_names_is_refused(self):
        reason = "It is the aggregate the whole context is about."
        bad = self.problems(["reservation/domain/Checkout.java"], {"reservation": {"Checkout": reason}})
        self.assertEqual(len(bad), 1)
        self.assertIn("named in the plan now", bad[0])

    def test_a_package_that_is_not_a_context_is_refused(self):
        bad = self.problems(["billing/domain/Invoice.java"])
        self.assertEqual(len(bad), 1)
        self.assertIn("com.homa.billing is not a context", bad[0])

    def test_an_integration_event_the_plan_does_not_list_is_refused(self):
        bad = self.problems(["ie/events/InvoiceSentIE.java"])
        self.assertEqual(len(bad), 1)
        self.assertIn("not one of the plan's integration events", bad[0])

    def test_the_real_code_follows_the_real_plan(self):
        plan = plan_check.PLAN.read_text(encoding="utf-8")
        additions = json.loads(plan_check.ADDITIONS.read_text(encoding="utf-8"))
        self.assertEqual(plan_check.check(plan, additions, plan_check.SOURCE), [])


if __name__ == "__main__":
    unittest.main()


class PlanTestsTest(unittest.TestCase):
    PLAN = """## Test cases
| Test | Layer | Case |
| --- | --- | --- |
| `moneyIsEqualByValue()` | D | Money |
| `reportBeforeTheJobStartIsRefused()` | U | Report |
### Rule gaps found by the tests
| `proposedTestIsNotChecked()` | D | later |
"""

    def failures(self, existing, pending=None, done=()):
        planned = plan_tests.plan_tests(self.PLAN)
        return plan_tests.check(planned, set(existing), pending or {}, set(done))

    def waiting(self, slice_id=6, reason="Support is not built"):
        return {"reportBeforeTheJobStartIsRefused": {"slice": slice_id, "reason": reason}}

    def test_the_plan_names_the_tests_between_its_test_cases_and_its_rule_gaps(self):
        self.assertEqual(
            plan_tests.plan_tests(self.PLAN),
            [("moneyIsEqualByValue", "D"), ("reportBeforeTheJobStartIsRefused", "U")])

    def test_a_method_is_a_test_when_it_has_a_test_annotation(self):
        with tempfile.TemporaryDirectory() as folder:
            (Path(folder) / "XTest.java").write_text(
                '@Test\n@Tag("RES-1")\nvoid moneyIsEqualByValue() {}\n@ArchTest\nstatic void kernelImportsOnlyTheJdk() {}\n'
                "void helper() {}\n",
                encoding="utf-8")
            self.assertEqual(plan_tests.tests_in(Path(folder)), {"moneyIsEqualByValue", "kernelImportsOnlyTheJdk"})

    def test_every_plan_test_built_or_waiting_passes(self):
        self.assertEqual(self.failures(["moneyIsEqualByValue"], self.waiting()), [])

    def test_a_plan_test_with_no_method_and_no_waiting_entry_fails(self):
        self.assertEqual(
            self.failures(["moneyIsEqualByValue"]),
            ["reportBeforeTheJobStartIsRefused: the plan names it but no test has that name"])

    def test_a_waiting_test_that_now_exists_fails(self):
        failures = self.failures(["moneyIsEqualByValue", "reportBeforeTheJobStartIsRefused"], self.waiting())
        self.assertEqual(
            failures,
            ["reportBeforeTheJobStartIsRefused: exists now, so remove it from quality/plan-tests-pending.json"])

    def test_a_waiting_test_whose_slice_is_done_fails(self):
        failures = self.failures(["moneyIsEqualByValue"], self.waiting(), done=[6])
        self.assertEqual(failures, ["reportBeforeTheJobStartIsRefused: waits for slice 6, which is done: build it"])

    def test_a_waiting_test_the_plan_does_not_name_fails(self):
        pending = {"ghost": {"slice": 7, "reason": "gone"}}
        failures = self.failures(["moneyIsEqualByValue"], {**self.waiting(), **pending})
        self.assertEqual(failures, ["ghost: pending but the plan does not name it"])

    def test_a_waiting_test_needs_its_reason(self):
        failures = self.failures(["moneyIsEqualByValue"], self.waiting(reason=""))
        self.assertEqual(failures, ["reportBeforeTheJobStartIsRefused: a pending test needs its reason"])

    def test_a_test_named_twice_in_the_plan_fails(self):
        planned = [("moneyIsEqualByValue", "D"), ("moneyIsEqualByValue", "U")]
        failures = plan_tests.check(planned, {"moneyIsEqualByValue"}, {}, set())
        self.assertEqual(failures, ["moneyIsEqualByValue: named more than once in the plan"])

    def test_the_real_plan_is_met_by_the_real_tests(self):
        planned, _, _, failures = plan_tests.repository_check()
        self.assertGreater(len(planned), 150)
        self.assertEqual(failures, [])
