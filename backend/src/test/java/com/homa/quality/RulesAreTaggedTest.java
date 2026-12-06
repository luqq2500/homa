package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Plan §7, Rules: the Features page and the tests agree. */
class RulesAreTaggedTest {

    private static final Path FEATURES = Path.of("..", "docs", "homa-mvp-features.md");

    @Test
    void everyRuleHasATaggedTestOrIsPendingAndEveryTagIsKnown() throws IOException {
        FeaturesPage page = FeaturesPage.read(FEATURES);

        assertThat(page.ruleIds()).as("rule IDs read from %s", FEATURES.toAbsolutePath()).isNotEmpty();
        assertThat(RuleTagCheck.violations(page.ruleIds(), page.names(), pendingRules(), TestTags.in("com.homa")))
                .isEmpty();
    }

    private static Set<String> pendingRules() throws IOException {
        try (InputStream in = RulesAreTaggedTest.class.getResourceAsStream("/pending-rules.txt")) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return Arrays.stream(text.split("\\R"))
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .collect(Collectors.toSet());
        }
    }
}
