package com.homa.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectPackage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestTag;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;

/**
 * Every test names the rule it proves with {@code @Tag("RES-5")}. The rule list is read from the Features
 * page's repo copy, so it is defined once. Nothing here is a business rule.
 *
 * <p>No tag may name an unknown rule. Rules without a test are listed; run with
 * {@code -Dhoma.rules.requireAll=true} to fail on them (the check for a finished MVP).
 */
class RuleTagCheckTest {

    private static final Path FEATURES = Path.of("..", "docs", "homa-mvp-features.md");
    private static final Pattern RULE_ROW = Pattern.compile("^\\| ([A-Z]+-\\d+) \\|");

    /** Tags for what the Features page names but does not number: the Until definition, the Compliance list. */
    private static final Set<String> NAMED_SECTIONS = Set.of("Until", "Compliance");

    @Test
    void noTagNamesAnUnknownRule() throws IOException {
        Set<String> rules = ruleIdsOnTheFeaturesPage();

        Set<String> unknown = new TreeSet<>(testTags().keySet());
        unknown.removeAll(rules);
        unknown.removeAll(NAMED_SECTIONS);

        assertThat(unknown).as("tags that are not a rule ID on the Features page").isEmpty();
    }

    @Test
    void everyRuleHasATestWhenRequired() throws IOException {
        Set<String> rules = ruleIdsOnTheFeaturesPage();

        Set<String> untested = new TreeSet<>(rules);
        untested.removeAll(testTags().keySet());

        System.out.printf("Rules with a tagged test: %d of %d%n", rules.size() - untested.size(), rules.size());
        if (Boolean.getBoolean("homa.rules.requireAll")) {
            assertThat(untested).as("rules without a tagged test").isEmpty();
        }
    }

    private static Set<String> ruleIdsOnTheFeaturesPage() throws IOException {
        Set<String> rules = new TreeSet<>();
        for (String line : Files.readAllLines(FEATURES)) {
            Matcher row = RULE_ROW.matcher(line);
            if (row.find()) {
                rules.add(row.group(1));
            }
        }
        assertThat(rules).as("rule IDs read from " + FEATURES).isNotEmpty();
        return rules;
    }

    /** Every tag on every test under com.homa, with the tests that carry it. */
    private static Map<String, Set<String>> testTags() {
        TestPlan plan = LauncherFactory.create().discover(
                LauncherDiscoveryRequestBuilder.request().selectors(selectPackage("com.homa")).build());

        Map<String, Set<String>> testsByTag = new TreeMap<>();
        for (TestIdentifier root : plan.getRoots()) {
            for (TestIdentifier test : plan.getDescendants(root)) {
                if (test.isTest()) {
                    for (TestTag tag : test.getTags()) {
                        testsByTag.computeIfAbsent(tag.getName(), name -> new TreeSet<>()).add(test.getDisplayName());
                    }
                }
            }
        }
        return testsByTag;
    }
}
