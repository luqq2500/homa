package com.homa.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.List;

/**
 * The dependency rules, checked by tooling: infra -> usecase -> domain -> kernel,
 * and bounded contexts talk only through integration events (ie).
 * A rule that matches no class yet passes; contexts appear slice by slice.
 */
@AnalyzeClasses(packages = "com.homa", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final List<String> CONTEXTS =
            List.of("customer", "provider", "reservation", "payment", "chat", "support", "rating");

    @ArchTest
    static void kernelImportsNothingButTheJdk(JavaClasses classes) {
        classes().that().resideInAPackage("com.homa.kernel..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("com.homa.kernel..", "java..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @ArchTest
    static void integrationEventsImportOnlyTheKernel(JavaClasses classes) {
        classes().that().resideInAPackage("com.homa.ie..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("com.homa.ie..", "com.homa.kernel..", "java..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @ArchTest
    static void domainImportsOnlyItsOwnDomainAndTheKernel(JavaClasses classes) {
        for (String context : CONTEXTS) {
            classes().that().resideInAPackage("com.homa." + context + ".domain..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("com.homa." + context + ".domain..", "com.homa.kernel..", "java..")
                    .allowEmptyShould(true)
                    .check(classes);
        }
    }

    @ArchTest
    static void usecaseImportsNoInfraAndNoFramework(JavaClasses classes) {
        for (String context : CONTEXTS) {
            classes().that().resideInAPackage("com.homa." + context + ".usecase..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage(
                            "com.homa." + context + ".usecase..",
                            "com.homa." + context + ".domain..",
                            "com.homa.ie..",
                            "com.homa.kernel..",
                            "java..")
                    .allowEmptyShould(true)
                    .check(classes);
        }
    }

    @ArchTest
    static void usecaseInterfacesNeverExposeDomainObjects(JavaClasses classes) {
        noClasses().that().resideInAPackage("..usecase.port.in..")
                .should().dependOnClassesThat().resideInAPackage("..domain..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @ArchTest
    static void controllersUseOnlyUsecaseInterfacesAndTheirDtos(JavaClasses classes) {
        noClasses().that().resideInAPackage("..infra.transport.controller..")
                .should().dependOnClassesThat(
                        resideInAPackage("..domain..")
                                .or(resideInAPackage("..usecase..")
                                        .and(not(resideInAnyPackage("..usecase.port.in..", "..usecase.dto..")))))
                .allowEmptyShould(true)
                .check(classes);
    }

    @ArchTest
    static void onlyTheCompositionRootSeesInfra(JavaClasses classes) {
        noClasses().that().resideOutsideOfPackages("..infra..", "com.homa.app..")
                .should().dependOnClassesThat().resideInAPackage("..infra..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @ArchTest
    static void noContextImportsAnother(JavaClasses classes) {
        slices().matching("com.homa.(" + String.join("|", CONTEXTS) + ")..")
                .should().notDependOnEachOther()
                .allowEmptyShould(true)
                .check(classes);
    }
}
