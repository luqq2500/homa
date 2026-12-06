package archfixture.tags;

import org.junit.jupiter.api.Tag;

/** Read by TestTagsTest; it has no test methods, so it never runs. */
@Tag("AAA-1")
class RepeatedTags {

    @Tag("BBB-2")
    @Tag("Until")
    void twoTagsOnOneMethod() {}

    static class Nested {
        @Tag("CCC-3")
        void tagInANestedClass() {}
    }
}
