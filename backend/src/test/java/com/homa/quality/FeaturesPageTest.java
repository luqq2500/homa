package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FeaturesPageTest {

    private static final FeaturesPage PAGE = FeaturesPage.of("""
            # 🏠 Homa MVP Features

            ## Compliance list

            | Term | Definition |
            | --- | --- |
            | **Until** | Up to, but not at, that time. |
            | **Protection Window** | From the job start. |

            | ID | Rule | Serves | Case |
            | --- | --- | --- | --- |
            | CUS-1 | A customer registers. See RES-26. | M1 | Aisyah. |
            | RES-26 | Each money line is rounded once. | M3 | RM7.94. |
            """);

    @Test
    void ruleIdsAreTheIdsThatStartATableRowInPageOrder() {
        assertThat(PAGE.ruleIds()).containsExactly("CUS-1", "RES-26");
    }

    @Test
    void namesAreTheGlossaryTermsAndHeadingsInTheFormATagUses() {
        assertThat(PAGE.names()).contains("until", "protection window", "compliance list", "homa mvp features");
    }

    @Test
    void aNameAndItsHyphenatedTagNormaliseToTheSameWords() {
        assertThat(FeaturesPage.normalise("Compliance-list")).isEqualTo(FeaturesPage.normalise("Compliance list"));
    }
}
