package com.homa.quality;

import java.nio.file.Path;

/** Run by Maven in the verify phase, after JaCoCo and PIT have written their reports. Exits 1 when a gate fails. */
public final class QualityGatesMain {

    private QualityGatesMain() {}

    public static void main(String[] args) {
        QualityGates.Result result = QualityGates.check(Path.of(args[0]), Path.of(args[1]), Boolean.parseBoolean(args[2]));
        result.report().forEach(line -> System.out.println("[quality] " + line));
        result.violations().forEach(line -> System.err.println("[quality] FAILED: " + line));
        if (!result.passed()) {
            System.exit(1);
        }
    }
}
