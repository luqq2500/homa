package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class RuleTagCheckTest {

    private static final Set<String> RULES = Set.of("CUS-1", "CUS-2", "RES-26");
    private static final Set<String> NAMES = Set.of("until", "compliance list");

    @Test
    void everyRuleTaggedOrPendingPasses() {
        assertThat(RuleTagCheck.violations(RULES, NAMES, Set.of("CUS-2"), Set.of("CUS-1", "RES-26", "Until"))).isEmpty();
    }

    @Test
    void aTagNamingARuleThatIsNotOnTheFeaturesPageFails() {
        assertThat(RuleTagCheck.violations(RULES, NAMES, Set.of(), Set.of("CUS-1", "CUS-2", "RES-26", "CUS-9")))
                .containsExactly("@Tag(\"CUS-9\") names a rule that is not on the Features page");
    }

    @Test
    void aTagNamingATermOrHeadingOnTheFeaturesPagePasses() {
        assertThat(RuleTagCheck.violations(Set.of(), NAMES, Set.of(), Set.of("Compliance-list", "Until"))).isEmpty();
    }

    @Test
    void aTagNamingNothingOnTheFeaturesPageFails() {
        assertThat(RuleTagCheck.violations(Set.of(), NAMES, Set.of(), Set.of("slow")))
                .containsExactly("@Tag(\"slow\") is neither a rule ID nor a term or heading on the Features page");
    }

    @Test
    void aRuleWithNoTestThatIsNotPendingFails() {
        assertThat(RuleTagCheck.violations(RULES, NAMES, Set.of("CUS-2"), Set.of("CUS-1")))
                .containsExactly("RES-26 has no test: tag one with @Tag(\"RES-26\"), or list it in pending-rules.txt");
    }

    @Test
    void aPendingRuleThatNowHasATestMustLeavePendingRules() {
        assertThat(RuleTagCheck.violations(RULES, NAMES, Set.of("CUS-1", "CUS-2", "RES-26"), Set.of("CUS-1", "RES-26")))
                .containsExactlyInAnyOrder(
                        "CUS-1 has a test: remove it from pending-rules.txt",
                        "RES-26 has a test: remove it from pending-rules.txt");
    }

    @Test
    void aPendingEntryNamingARuleThatIsNotOnTheFeaturesPageFails() {
        assertThat(RuleTagCheck.violations(RULES, NAMES, Set.of("CUS-2", "CUS-7"), Set.of("CUS-1", "RES-26")))
                .containsExactly("CUS-7 is in pending-rules.txt but is not on the Features page");
    }
}
