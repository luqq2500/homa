package com.homa.architecture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * A rule that cannot fail proves nothing, and every context starts empty. Each rule is run against fixtures that
 * follow it ({@code archfixture.good}) and fixtures that break it ({@code archfixture.bad}), and the failure must name
 * the class that breaks it.
 */
class ArchitectureRulesTest {

    private static final JavaClasses GOOD = new ClassFileImporter().importPackages("archfixture.good");
    private static final JavaClasses BAD = new ClassFileImporter().importPackages("archfixture.bad");
    private static final HomaArchitecture ON_GOOD = new HomaArchitecture("archfixture.good");
    private static final HomaArchitecture ON_BAD = new HomaArchitecture("archfixture.bad");

    private static void isEnforced(Function<HomaArchitecture, ArchRule> rule, String... breakers) {
        rule.apply(ON_GOOD).check(GOOD);
        for (String breaker : breakers) {
            assertThatThrownBy(() -> rule.apply(ON_BAD).check(BAD))
                    .as("the rule should name %s", breaker)
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining(breaker);
        }
    }

    @Test
    void kernelDependsOnNothingButTheJdk() {
        isEnforced(HomaArchitecture::kernelDependsOnNothingButTheJdk, "KernelLeak");
    }

    @Test
    void domainDependsOnlyOnTheKernelAndItsOwnDomain() {
        isEnforced(HomaArchitecture::domainDependsOnlyOnTheKernelAndItsOwnDomain,
                "DomainUsesSpring", "DomainUsesUsecase", "DomainUsesEvent", "CustomerUsesReservation");
    }

    @Test
    void usecaseDependsOnlyOnItsDomainTheKernelAndEvents() {
        isEnforced(HomaArchitecture::usecaseDependsOnlyOnItsDomainTheKernelAndEvents,
                "UsecaseUsesInfra", "UsecaseUsesSpring");
    }

    @Test
    void controllersReachTheContextOnlyThroughPortInAndItsDtos() {
        isEnforced(HomaArchitecture::controllersReachTheContextOnlyThroughPortInAndItsDtos,
                "ControllerUsesDomain", "ControllerUsesUsecaseImpl", "ControllerUsesRepository");
    }

    @Test
    void contextsTalkOnlyThroughIntegrationEvents() {
        isEnforced(HomaArchitecture::contextsTalkOnlyThroughIntegrationEvents,
                "CustomerUsesReservation", "PaymentUsesReservation");
    }

    @Test
    void integrationEventsDependOnlyOnTheKernel() {
        isEnforced(HomaArchitecture::integrationEventsDependOnlyOnTheKernel, "CarriesDomainIE");
    }

    @Test
    void integrationEventsAreRecords() {
        isEnforced(HomaArchitecture::integrationEventsAreRecords, "NotARecordIE");
    }

    @Test
    void topLevelIntegrationEventsImplementTheEventContract() {
        isEnforced(HomaArchitecture::topLevelIntegrationEventsImplementTheEventContract, "NoContractIE");
    }

    @Test
    void topLevelIntegrationEventsEndWithIE() {
        isEnforced(HomaArchitecture::topLevelIntegrationEventsEndWithIE, "BadlyNamed");
    }

    @Test
    void sharedModulesDoNotDependOnContexts() {
        isEnforced(HomaArchitecture::sharedModulesDoNotDependOnContexts, "SharedUsesContext");
    }

    @Test
    void onlyTheCompositionRootDependsOnApp() {
        isEnforced(HomaArchitecture::onlyTheCompositionRootDependsOnApp, "UsesApp");
    }

    @Test
    void portsAreInterfaces() {
        isEnforced(HomaArchitecture::portsAreInterfaces, "PortIsAClass");
    }

    @Test
    void packagesFollowThePlanLayout() {
        isEnforced(HomaArchitecture::packagesFollowThePlanLayout, "Booking", "StrayInContextRoot", "UnknownLayer");
    }
}
