package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RatchetTest {

    private static Ratchet linesOf(String scope, String score) {
        Properties lines = new Properties();
        lines.setProperty("mutation." + scope, score);
        return Ratchet.of(lines);
    }

    @Test
    void aScoreBelowItsLastPassingScoreFails() {
        assertThat(linesOf("kernel-and-domain", "95").violations("kernel-and-domain", new MutationReport(100, 94, 0)))
                .containsExactly("Mutation kernel-and-domain scores 94.0%, below its last passing score of 95%");
    }

    @Test
    void aScoreAtOrAboveItsLastPassingScorePasses() {
        Ratchet ratchet = linesOf("kernel-and-domain", "95");

        assertThat(ratchet.violations("kernel-and-domain", new MutationReport(100, 95, 0))).isEmpty();
        assertThat(ratchet.violations("kernel-and-domain", new MutationReport(100, 99, 0))).isEmpty();
    }

    @Test
    void aScopeWithMutationsButNoLineMustRecordItsScore() {
        assertThat(Ratchet.of(new Properties()).violations("usecase", new MutationReport(10, 9, 0)))
                .singleElement().asString().contains("has no line in quality/ratchet.properties");
    }

    @Test
    void aScopeWithoutMutationsHasNothingToRatchet() {
        assertThat(Ratchet.of(new Properties()).violations("usecase", new MutationReport(0, 0, 0))).isEmpty();
    }

    @Test
    void raisingMovesALineUpToTheWholePercentReachedAndNeverDown(@TempDir Path dir) throws IOException {
        Ratchet ratchet = linesOf("kernel-and-domain", "90");

        ratchet.raise("kernel-and-domain", new MutationReport(1000, 947, 0));
        ratchet.raise("kernel-and-domain", new MutationReport(100, 91, 0));
        ratchet.raise("usecase", new MutationReport(10, 8, 0));
        ratchet.raise("rating", new MutationReport(0, 0, 0));
        Path file = dir.resolve("ratchet.properties");
        ratchet.write(file);

        String written = Files.readString(file);
        assertThat(written).contains("mutation.kernel-and-domain=94").contains("mutation.usecase=80").doesNotContain("rating");
    }
}
