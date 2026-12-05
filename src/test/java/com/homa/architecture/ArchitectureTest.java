package com.homa.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

/** The architecture rules against Homa's real classes. Test classes, and so the rule fixtures, are left out. */
@AnalyzeClasses(packages = "com.homa", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static void kernelImportsOnlyTheJdk(JavaClasses classes) {
        ArchitectureRules.KERNEL_IMPORTS_ONLY_THE_JDK.check(classes);
    }

    @ArchTest
    static void ieImportsOnlyKernel(JavaClasses classes) {
        ArchitectureRules.IE_IMPORTS_ONLY_KERNEL.check(classes);
    }

    @ArchTest
    static void domainImportsOnlyKernel(JavaClasses classes) {
        ArchitectureRules.DOMAIN_IMPORTS_ONLY_KERNEL.check(classes);
    }

    @ArchTest
    static void usecaseImportsNoInfraOrFramework(JavaClasses classes) {
        ArchitectureRules.USECASE_IMPORTS_NO_INFRA_OR_FRAMEWORK.check(classes);
    }

    @ArchTest
    static void noContextImportsAnother(JavaClasses classes) {
        ArchitectureRules.NO_CONTEXT_IMPORTS_ANOTHER.check(classes);
    }

    @ArchTest
    static void controllersDependOnlyOnPortInAndDtos(JavaClasses classes) {
        ArchitectureRules.CONTROLLERS_DEPEND_ONLY_ON_PORT_IN_AND_DTO.check(classes);
    }

    @ArchTest
    static void handlerImplementationsLiveInUsecaseIe(JavaClasses classes) {
        ArchitectureRules.IE_HANDLERS_ARE_IMPLEMENTED_IN_USECASE_IE.check(classes);
    }

    @ArchTest
    static void interfaceAndImplementationNeverShareAFile(JavaClasses classes) {
        ArchitectureRules.INTERFACE_AND_IMPLEMENTATION_NEVER_SHARE_A_FILE.check(classes);
    }

    @ArchTest
    static void everyModuleKeepsToItsAllowlist(JavaClasses classes) {
        ArchitectureRules.DEPENDENCIES_POINT_INWARD.check(classes);
    }

    @ArchTest
    static void everyContextClassIsInALayer(JavaClasses classes) {
        ArchitectureRules.EVERY_CONTEXT_CLASS_IS_IN_A_LAYER.check(classes);
    }
}
