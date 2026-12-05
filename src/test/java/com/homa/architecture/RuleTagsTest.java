package com.homa.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The build step that ties the tests to the features page (also run as tools/rule_tags.py in CI): every rule of a
 * finished slice is proved by a tagged test, and no test is tagged with a rule that is not on the page.
 */
class RuleTagsTest {

    private static final String PREFIXES = "FIND|RES|CHAT|CHANGE|JOB|REPORT|RATE|SETUP|TEAM|OFFER|HANDLE|PAID";
    private static final Pattern RULE_ROW = Pattern.compile("^\\| ((?:" + PREFIXES + ")-\\d+) \\|", Pattern.MULTILINE);
    private static final Pattern RULE_LIKE = Pattern.compile("^[A-Z]+-\\d+$");
    private static final Pattern TAG = Pattern.compile("@Tag\\(\\s*\"([^\"]+)\"\\s*\\)");
    private static final Pattern DONE_SLICE_RULES =
            Pattern.compile("\"done\":\\s*true,\\s*\"rules\":\\s*\\[([^\\]]*)\\]");
    private static final Pattern RANGE = Pattern.compile("^([A-Z]+)-(\\d+)\\.\\.(\\d+)$");

    private static Set<String> rulesOnThePage() throws IOException {
        Set<String> rules = new LinkedHashSet<>();
        Matcher row = RULE_ROW.matcher(Files.readString(Path.of("docs/homa-mvp-features.md")));
        while (row.find()) {
            rules.add(row.group(1));
        }
        return rules;
    }

    private static Set<String> rulesOfFinishedSlices() throws IOException {
        Set<String> rules = new LinkedHashSet<>();
        Matcher slice = DONE_SLICE_RULES.matcher(Files.readString(Path.of("quality/slices.json")));
        while (slice.find()) {
            Matcher spec = Pattern.compile("\"([^\"]+)\"").matcher(slice.group(1));
            while (spec.find()) {
                rules.addAll(expand(spec.group(1)));
            }
        }
        return rules;
    }

    private static List<String> expand(String spec) {
        Matcher range = RANGE.matcher(spec);
        if (!range.matches()) {
            return List.of(spec);
        }
        List<String> rules = new ArrayList<>();
        for (int n = Integer.parseInt(range.group(2)); n <= Integer.parseInt(range.group(3)); n++) {
            rules.add(range.group(1) + "-" + n);
        }
        return rules;
    }

    private static Set<String> tagsInTheTests() throws IOException {
        Set<String> tags = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/test/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher tag = TAG.matcher(Files.readString(file));
                while (tag.find()) {
                    tags.add(tag.group(1));
                }
            }
        }
        return tags;
    }

    @Test
    void everyRuleIdHasATaggedTest() throws IOException {
        Set<String> onThePage = rulesOnThePage();
        Set<String> finished = rulesOfFinishedSlices();

        assertThat(onThePage).hasSize(81);
        assertThat(onThePage).containsAll(finished);
        assertThat(tagsInTheTests()).containsAll(finished);
    }

    @Test
    void noTestTagsAnUnknownRuleId() throws IOException {
        Set<String> ruleLikeTags = new LinkedHashSet<>();
        for (String tag : tagsInTheTests()) {
            if (RULE_LIKE.matcher(tag).matches()) {
                ruleLikeTags.add(tag);
            }
        }

        assertThat(rulesOnThePage()).containsAll(ruleLikeTags);
    }
}
