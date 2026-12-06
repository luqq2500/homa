package com.homa.quality;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * The rule gate of plan §7. A rule has a test when a test is tagged with its ID. Until its slice ships, a rule is
 * listed in pending-rules.txt; the list can only shrink, because a rule with a test must leave it and a rule that
 * loses its last test must come back to it, where the review sees it.
 */
final class RuleTagCheck {

    private static final Pattern RULE_ID = Pattern.compile("[A-Z]{2,4}-\\d+");

    private RuleTagCheck() {}

    static List<String> violations(Set<String> ruleIds, Set<String> names, Set<String> pending, Set<String> tags) {
        List<String> violations = new ArrayList<>();
        Set<String> tagged = new TreeSet<>();

        for (String tag : new TreeSet<>(tags)) {
            if (RULE_ID.matcher(tag).matches()) {
                if (ruleIds.contains(tag)) {
                    tagged.add(tag);
                } else {
                    violations.add("@Tag(\"" + tag + "\") names a rule that is not on the Features page");
                }
            } else if (!names.contains(FeaturesPage.normalise(tag))) {
                violations.add("@Tag(\"" + tag + "\") is neither a rule ID nor a term or heading on the Features page");
            }
        }
        for (String id : new TreeSet<>(pending)) {
            if (!ruleIds.contains(id)) {
                violations.add(id + " is in pending-rules.txt but is not on the Features page");
            }
        }
        for (String id : ruleIds) {
            boolean hasTest = tagged.contains(id);
            boolean isPending = pending.contains(id);
            if (!hasTest && !isPending) {
                violations.add(id + " has no test: tag one with @Tag(\"" + id + "\"), or list it in pending-rules.txt");
            }
            if (hasTest && isPending) {
                violations.add(id + " has a test: remove it from pending-rules.txt");
            }
        }
        return violations;
    }
}
