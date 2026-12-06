package com.homa.quality;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** A mutation score may rise but never fall: each scope's last passing score is kept in a file the review can see. */
final class Ratchet {

    private final Properties lines;

    private Ratchet(Properties lines) {
        this.lines = lines;
    }

    static Ratchet read(Path file) {
        Properties lines = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            lines.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file.toAbsolutePath(), e);
        }
        return new Ratchet(lines);
    }

    static Ratchet of(Properties lines) {
        return new Ratchet(lines);
    }

    /** What is wrong with a scope's score, or nothing. */
    List<String> violations(String scope, MutationReport report) {
        List<String> violations = new ArrayList<>();
        if (report.isEmpty()) {
            return violations;
        }
        String line = lines.getProperty(key(scope));
        if (line == null) {
            violations.add("Mutation " + scope + " scores " + percent(report.score())
                    + " and has no line in quality/ratchet.properties: run with -Dratchet.update=true and commit it");
        } else if (report.score() < Integer.parseInt(line)) {
            violations.add("Mutation " + scope + " scores " + percent(report.score())
                    + ", below its last passing score of " + line + "%");
        }
        return violations;
    }

    /** Raises a scope's line to the whole percent it just reached. It never lowers one. */
    void raise(String scope, MutationReport report) {
        if (report.isEmpty()) {
            return;
        }
        int reached = (int) Math.floor(report.score());
        String line = lines.getProperty(key(scope));
        if (line == null || reached > Integer.parseInt(line)) {
            lines.setProperty(key(scope), Integer.toString(reached));
        }
    }

    void write(Path file) {
        try (OutputStream out = Files.newOutputStream(file)) {
            lines.store(out, "Last passing mutation scores in whole percent (plan section 7). The build fails below a line.");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file.toAbsolutePath(), e);
        }
    }

    private static String key(String scope) {
        return "mutation." + scope;
    }

    static String percent(double score) {
        return String.format("%.1f%%", score);
    }
}
