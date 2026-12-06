package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MutationReportTest {

    @Test
    void scoreCountsEveryMutationAndTestStrengthOnlyTheCoveredOnes(@TempDir Path dir) throws IOException {
        Path xml = dir.resolve("mutations.xml");
        Files.writeString(xml, """
                <?xml version="1.0" encoding="UTF-8"?>
                <mutations partial="true">
                <mutation detected='true' status='KILLED' numberOfTestsRun='1'><mutatedClass>a.A</mutatedClass></mutation>
                <mutation detected='true' status='TIMED_OUT' numberOfTestsRun='1'><mutatedClass>a.A</mutatedClass></mutation>
                <mutation detected='false' status='SURVIVED' numberOfTestsRun='1'><mutatedClass>a.A</mutatedClass></mutation>
                <mutation detected='false' status='NO_COVERAGE' numberOfTestsRun='0'><mutatedClass>a.A</mutatedClass></mutation>
                </mutations>
                """);

        MutationReport report = MutationReport.read(xml);

        assertThat(report).isEqualTo(new MutationReport(4, 2, 1));
        assertThat(report.score()).isEqualTo(50.0);
        assertThat(report.testStrength()).isCloseTo(66.67, org.assertj.core.data.Offset.offset(0.01));
        assertThat(report.isEmpty()).isFalse();
    }

    @Test
    void aReportWithNoMutationsIsEmpty(@TempDir Path dir) throws IOException {
        Path xml = dir.resolve("mutations.xml");
        Files.writeString(xml, "<?xml version=\"1.0\"?><mutations partial=\"true\"></mutations>");

        assertThat(MutationReport.read(xml).isEmpty()).isTrue();
    }
}
