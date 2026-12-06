package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TestTagsTest {

    @Test
    void readsEveryTagOnClassesAndMethodsIncludingRepeatedTagsAndNestedClasses() {
        assertThat(TestTags.in("archfixture.tags")).containsExactly("AAA-1", "BBB-2", "CCC-3", "Until");
    }
}
