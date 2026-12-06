package com.homa.quality;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the repo copy of the Features page defines: its rule IDs, and the terms and headings a test may be tagged with. */
final class FeaturesPage {

    private static final Pattern RULE_ROW = Pattern.compile("^\\| ([A-Z]{2,4}-\\d+) \\|", Pattern.MULTILINE);
    private static final Pattern TERM_ROW = Pattern.compile("^\\| \\*\\*([^*|]+)\\*\\* \\|", Pattern.MULTILINE);
    private static final Pattern HEADING = Pattern.compile("^#{1,6} (.+)$", Pattern.MULTILINE);

    private final String markdown;

    private FeaturesPage(String markdown) {
        this.markdown = markdown;
    }

    static FeaturesPage of(String markdown) {
        return new FeaturesPage(markdown);
    }

    static FeaturesPage read(Path file) {
        try {
            return of(Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the Features page copy at " + file.toAbsolutePath(), e);
        }
    }

    /** Every rule ID that starts a table row, in page order. */
    Set<String> ruleIds() {
        return firstGroups(RULE_ROW, false);
    }

    /** The terms in the glossary and the headings, normalised for comparison with a tag. */
    Set<String> names() {
        Set<String> names = firstGroups(TERM_ROW, true);
        names.addAll(firstGroups(HEADING, true));
        return names;
    }

    /** "Compliance list" and the tag "Compliance-list" are the same name. */
    static String normalise(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private Set<String> firstGroups(Pattern pattern, boolean normalised) {
        Set<String> found = new LinkedHashSet<>();
        Matcher m = pattern.matcher(markdown);
        while (m.find()) {
            found.add(normalised ? normalise(m.group(1)) : m.group(1));
        }
        return found;
    }
}
