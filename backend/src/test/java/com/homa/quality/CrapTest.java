package com.homa.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrapTest {

    @Test
    void aFullyCoveredMethodScoresItsComplexityAndPassesUpToFive() {
        assertThat(new Crap.Method("m", 5, 1.0).crap()).isEqualTo(5.0);
        assertThat(Crap.violations(List.of(new Crap.Method("m", 5, 1.0)))).isEmpty();
    }

    @Test
    void aMethodWithABranchFailsWhenNothingCoversIt() {
        assertThat(new Crap.Method("m", 2, 0.0).crap()).isEqualTo(6.0);
        assertThat(Crap.violations(List.of(new Crap.Method("m", 2, 0.0)))).hasSize(1);
    }

    @Test
    void aStraightLineMethodPassesEvenWhenNothingCoversIt() {
        assertThat(new Crap.Method("m", 1, 0.0).crap()).isEqualTo(2.0);
        assertThat(Crap.violations(List.of(new Crap.Method("m", 1, 0.0)))).isEmpty();
    }

    @Test
    void coverageLowersTheIndex() {
        assertThat(new Crap.Method("m", 4, 0.5).crap()).isEqualTo(6.0);
        assertThat(new Crap.Method("m", 4, 0.75).crap()).isEqualTo(4.25);
    }

    @Test
    void theWorstMethodIsNamedFirst() {
        List<String> violations = Crap.violations(List.of(
                new Crap.Method("a.A.mild", 2, 0.0), new Crap.Method("b.B.worst", 8, 0.0), new Crap.Method("c.C.fine", 1, 1.0)));

        assertThat(violations).hasSize(2);
        assertThat(violations.get(0)).startsWith("b.B.worst: CRAP 72.0 (complexity 8, 0% covered)");
        assertThat(violations.get(1)).startsWith("a.A.mild: CRAP 6.0");
    }

    @Test
    void methodsAreReadFromAJacocoReportSkippingTheAbstractOnes(@TempDir Path dir) throws IOException {
        Path report = dir.resolve("jacoco.xml");
        Files.writeString(report, """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
                <report name="homa">
                  <package name="com/homa/kernel">
                    <class name="com/homa/kernel/Money" sourcefilename="Money.java">
                      <method name="ofRinggit" desc="(Ljava/math/BigDecimal;)Lcom/homa/kernel/Money;" line="9">
                        <counter type="INSTRUCTION" missed="2" covered="6"/>
                        <counter type="BRANCH" missed="0" covered="2"/>
                        <counter type="COMPLEXITY" missed="1" covered="2"/>
                      </method>
                      <method name="abstractOne" desc="()V" line="3"/>
                    </class>
                  </package>
                </report>
                """);

        List<Crap.Method> methods = Crap.methodsIn(report);

        assertThat(methods).containsExactly(new Crap.Method("com.homa.kernel.Money.ofRinggit", 3, 0.75));
    }
}
