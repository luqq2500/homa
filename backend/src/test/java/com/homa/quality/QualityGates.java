package com.homa.quality;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The gates that need the reports of a finished build (plan §7): CRAP below 6 for every method, and no mutation score
 * below its last passing one. The mutation thresholds (90 and 80) are PIT's own, set in the pom.
 */
final class QualityGates {

    static final List<String> MUTATION_SCOPES = List.of("kernel-and-domain", "usecase");

    record Result(List<String> report, List<String> violations) {
        boolean passed() {
            return violations.isEmpty();
        }
    }

    private QualityGates() {}

    static Result check(Path target, Path ratchetFile, boolean raise) {
        List<String> report = new ArrayList<>();
        List<String> violations = new ArrayList<>();

        List<Crap.Method> methods = Crap.methodsIn(target.resolve("site/jacoco/jacoco.xml"));
        violations.addAll(Crap.violations(methods));
        methods.stream().max(java.util.Comparator.comparingDouble(Crap.Method::crap)).ifPresent(worst -> report.add(
                String.format("CRAP: %d methods, worst %.1f (%s), limit %.0f", methods.size(), worst.crap(), worst.name(), Crap.LIMIT)));

        Ratchet ratchet = Ratchet.read(ratchetFile);
        for (String scope : MUTATION_SCOPES) {
            Path reports = target.resolve("pit-reports").resolve(scope);
            if (!Files.isDirectory(reports)) {
                violations.add("No PIT report directory for " + scope + " at " + reports + ": mutation testing did not run");
                continue;
            }
            // PIT leaves its directory empty when the scope has no classes yet.
            Path mutations = reports.resolve("mutations.xml");
            MutationReport mutation = Files.exists(mutations) ? MutationReport.read(mutations) : new MutationReport(0, 0, 0);
            report.add(describe(scope, mutation));
            violations.addAll(ratchet.violations(scope, mutation));
            if (raise) {
                ratchet.raise(scope, mutation);
            }
        }
        if (raise) {
            ratchet.write(ratchetFile);
        }
        return new Result(report, violations);
    }

    private static String describe(String scope, MutationReport report) {
        return report.isEmpty()
                ? "Mutation " + scope + ": no mutations yet"
                : String.format("Mutation %s: score %s (%d of %d detected), test strength %s",
                        scope, Ratchet.percent(report.score()), report.detected(), report.total(), Ratchet.percent(report.testStrength()));
    }
}
