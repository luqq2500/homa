package com.homa.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** The real code follows the plan's layout and dependency rules. The rules themselves are proven in {@link ArchitectureRulesTest}. */
@AnalyzeClasses(packages = "com.homa", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final HomaArchitecture RULES = new HomaArchitecture("com.homa");

    @ArchTest
    static final ArchRule kernelDependsOnNothingButTheJdk = RULES.kernelDependsOnNothingButTheJdk();

    @ArchTest
    static final ArchRule domainDependsOnlyOnTheKernelAndItsOwnDomain = RULES.domainDependsOnlyOnTheKernelAndItsOwnDomain();

    @ArchTest
    static final ArchRule usecaseDependsOnlyOnItsDomainTheKernelAndEvents =
            RULES.usecaseDependsOnlyOnItsDomainTheKernelAndEvents();

    @ArchTest
    static final ArchRule controllersReachTheContextOnlyThroughPortInAndItsDtos =
            RULES.controllersReachTheContextOnlyThroughPortInAndItsDtos();

    @ArchTest
    static final ArchRule contextsTalkOnlyThroughIntegrationEvents = RULES.contextsTalkOnlyThroughIntegrationEvents();

    @ArchTest
    static final ArchRule integrationEventsDependOnlyOnTheKernel = RULES.integrationEventsDependOnlyOnTheKernel();

    @ArchTest
    static final ArchRule integrationEventsAreRecords = RULES.integrationEventsAreRecords();

    @ArchTest
    static final ArchRule topLevelIntegrationEventsImplementTheEventContract =
            RULES.topLevelIntegrationEventsImplementTheEventContract();

    @ArchTest
    static final ArchRule topLevelIntegrationEventsEndWithIE = RULES.topLevelIntegrationEventsEndWithIE();

    @ArchTest
    static final ArchRule sharedModulesDoNotDependOnContexts = RULES.sharedModulesDoNotDependOnContexts();

    @ArchTest
    static final ArchRule onlyTheCompositionRootDependsOnApp = RULES.onlyTheCompositionRootDependsOnApp();

    @ArchTest
    static final ArchRule portsAreInterfaces = RULES.portsAreInterfaces();

    @ArchTest
    static final ArchRule packagesFollowThePlanLayout = RULES.packagesFollowThePlanLayout();
}
