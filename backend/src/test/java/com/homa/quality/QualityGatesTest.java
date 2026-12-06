package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QualityGatesTest {

    @TempDir
    Path target;

    private Path ratchetFile;

    @BeforeEach
    void aFinishedBuildWithTheKernelFullyMutationTested() throws IOException {
        Files.createDirectories(target.resolve("site/jacoco"));
        Files.writeString(target.resolve("site/jacoco/jacoco.xml"), jacoco(0, 10, 0, 1));
        writeMutations("kernel-and-domain", 9, 9);
        writeMutations("usecase", 0, 0);
        ratchetFile = target.resolve("ratchet.properties");
        Files.writeString(ratchetFile, "mutation.kernel-and-domain=100\n");
    }

    @Test
    void aBuildWithinEveryGatePasses() {
        QualityGates.Result result = QualityGates.check(target, ratchetFile, false);

        assertThat(result.passed()).isTrue();
        assertThat(result.report()).anyMatch(line -> line.equals("CRAP: 1 methods, worst 1.0 (a.A.m), limit 6"))
                .anyMatch(line -> line.equals("Mutation kernel-and-domain: score 100.0% (9 of 9 detected), test strength 100.0%"))
                .anyMatch(line -> line.equals("Mutation usecase: no mutations yet"));
    }

    @Test
    void anUntestedMethodWithABranchFailsTheBuild() throws IOException {
        Files.writeString(target.resolve("site/jacoco/jacoco.xml"), jacoco(10, 0, 1, 1));

        assertThat(QualityGates.check(target, ratchetFile, false).violations())
                .containsExactly("a.A.m: CRAP 6.0 (complexity 2, 0% covered) must be below 6");
    }

    @Test
    void aMutationScoreBelowItsLastPassingScoreFailsTheBuild() throws IOException {
        writeMutations("kernel-and-domain", 10, 9);

        assertThat(QualityGates.check(target, ratchetFile, false).violations())
                .containsExactly("Mutation kernel-and-domain scores 90.0%, below its last passing score of 100%");
    }

    @Test
    void aMissingPitReportDirectoryFailsTheBuildBecauseMutationTestingDidNotRun() throws IOException {
        Files.delete(target.resolve("pit-reports/usecase/mutations.xml"));
        Files.delete(target.resolve("pit-reports/usecase"));

        assertThat(QualityGates.check(target, ratchetFile, false).violations())
                .singleElement().asString().startsWith("No PIT report directory for usecase");
    }

    @Test
    void aScopeWithNothingToMutateYetLeavesAnEmptyDirectoryAndPasses() throws IOException {
        Files.delete(target.resolve("pit-reports/usecase/mutations.xml"));

        QualityGates.Result result = QualityGates.check(target, ratchetFile, false);

        assertThat(result.passed()).isTrue();
        assertThat(result.report()).contains("Mutation usecase: no mutations yet");
    }

    @Test
    void raisingRewritesTheRatchetFileWithTheScoresReached() throws IOException {
        Files.writeString(ratchetFile, "mutation.kernel-and-domain=80\n");

        QualityGates.check(target, ratchetFile, true);

        assertThat(Files.readString(ratchetFile)).contains("mutation.kernel-and-domain=100");
    }

    /** One method a.A.m with the given JaCoCo counters. */
    private static String jacoco(int missedInstructions, int coveredInstructions, int missedComplexity, int coveredComplexity) {
        return """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
                <report name="homa"><package name="a"><class name="a/A" sourcefilename="A.java">
                  <method name="m" desc="()V" line="1">
                    <counter type="INSTRUCTION" missed="%d" covered="%d"/>
                    <counter type="COMPLEXITY" missed="%d" covered="%d"/>
                  </method>
                </class></package></report>
                """.formatted(missedInstructions, coveredInstructions, missedComplexity, coveredComplexity);
    }

    private void writeMutations(String scope, int total, int detected) throws IOException {
        Path dir = Files.createDirectories(target.resolve("pit-reports").resolve(scope));
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\"?><mutations partial=\"true\">");
        for (int i = 0; i < total; i++) {
            boolean killed = i < detected;
            xml.append("<mutation detected='").append(killed).append("' status='").append(killed ? "KILLED" : "SURVIVED").append("'></mutation>");
        }
        Files.writeString(dir.resolve("mutations.xml"), xml.append("</mutations>").toString());
    }
}
