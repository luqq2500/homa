package com.homa.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** The architecture rules against Homa's real classes. Test classes, and so the rule fixtures, are left out. */
@AnalyzeClasses(packages = "com.homa", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule dependenciesPointInward = ArchitectureRules.DEPENDENCIES_POINT_INWARD;

    @ArchTest
    static final ArchRule everyContextClassIsInALayer = ArchitectureRules.EVERY_CONTEXT_CLASS_IS_IN_A_LAYER;

    @ArchTest
    static final ArchRule controllersDependOnlyOnPortInAndDto = ArchitectureRules.CONTROLLERS_DEPEND_ONLY_ON_PORT_IN_AND_DTO;

    @ArchTest
    static final ArchRule ieHandlersAreImplementedInUsecaseIe = ArchitectureRules.IE_HANDLERS_ARE_IMPLEMENTED_IN_USECASE_IE;

    @ArchTest
    static final ArchRule interfaceAndImplementationNeverShareAFile =
            ArchitectureRules.INTERFACE_AND_IMPLEMENTATION_NEVER_SHARE_A_FILE;
}
