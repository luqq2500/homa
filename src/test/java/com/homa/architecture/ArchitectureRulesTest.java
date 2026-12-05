package com.homa.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.kernel.Money;
import com.homa.other.domain.NosyEntity;
import com.homa.sample.Stray;
import com.homa.sample.domain.CleanEntity;
import com.homa.sample.domain.LeakyEntity;
import com.homa.sample.infra.SampleRepository;
import com.homa.sample.infra.transport.controller.GoodController;
import com.homa.sample.infra.transport.controller.GreedyController;
import com.homa.sample.usecase.FrameworkUsingUsecase;
import com.homa.sample.usecase.MisplacedHandler;
import com.homa.sample.usecase.SampleUsecaseImpl;
import com.homa.sample.usecase.ie.HandleSampleCreatedIE;
import com.homa.sample.usecase.port.in.SelfImplementing;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

/**
 * Proves each rule flags what it should and leaves compliant code alone, using the sample classes under
 * {@code com.homa.sample} and {@code com.homa.other}. {@link ArchitectureTest} leaves those out.
 */
class ArchitectureRulesTest {

    private static boolean violates(ArchRule rule, Class<?>... classes) {
        return rule.evaluate(new ClassFileImporter().importClasses(classes)).hasViolation();
    }

    @Test
    void aDomainClassThatImportsItsOwnInfraIsFlagged() {
        assertThat(violates(ArchitectureRules.DEPENDENCIES_POINT_INWARD, LeakyEntity.class, SampleRepository.class))
                .isTrue();
    }

    @Test
    void aDomainClassThatImportsAnotherContextIsFlagged() {
        assertThat(violates(ArchitectureRules.DEPENDENCIES_POINT_INWARD, NosyEntity.class, CleanEntity.class))
                .isTrue();
    }

    @Test
    void aUsecaseThatImportsAFrameworkIsFlagged() {
        assertThat(violates(ArchitectureRules.DEPENDENCIES_POINT_INWARD, FrameworkUsingUsecase.class)).isTrue();
    }

    @Test
    void codeThatKeepsToItsAllowlistIsNotFlagged() {
        assertThat(violates(
                        ArchitectureRules.DEPENDENCIES_POINT_INWARD,
                        CleanEntity.class,
                        SampleRepository.class,
                        SampleUsecaseImpl.class,
                        GoodController.class,
                        HandleSampleCreatedIE.class,
                        Money.class))
                .isFalse();
    }

    @Test
    void aClassInAContextButInNoLayerIsFlagged() {
        assertThat(violates(ArchitectureRules.EVERY_CONTEXT_CLASS_IS_IN_A_LAYER, Stray.class)).isTrue();
        assertThat(violates(ArchitectureRules.EVERY_CONTEXT_CLASS_IS_IN_A_LAYER, CleanEntity.class, Money.class))
                .isFalse();
    }

    @Test
    void aControllerThatReachesAUsecaseImplementationIsFlagged() {
        assertThat(violates(ArchitectureRules.CONTROLLERS_DEPEND_ONLY_ON_PORT_IN_AND_DTO, GreedyController.class))
                .isTrue();
        assertThat(violates(ArchitectureRules.CONTROLLERS_DEPEND_ONLY_ON_PORT_IN_AND_DTO, GoodController.class))
                .isFalse();
    }

    @Test
    void anIeHandlerImplementedOutsideUsecaseIeIsFlagged() {
        assertThat(violates(ArchitectureRules.IE_HANDLERS_ARE_IMPLEMENTED_IN_USECASE_IE, MisplacedHandler.class))
                .isTrue();
        assertThat(violates(ArchitectureRules.IE_HANDLERS_ARE_IMPLEMENTED_IN_USECASE_IE, HandleSampleCreatedIE.class))
                .isFalse();
    }

    @Test
    void anImplementationInTheSameFileAsItsInterfaceIsFlagged() {
        assertThat(violates(
                        ArchitectureRules.INTERFACE_AND_IMPLEMENTATION_NEVER_SHARE_A_FILE,
                        SelfImplementing.class,
                        SelfImplementing.Impl.class))
                .isTrue();
        assertThat(violates(
                        ArchitectureRules.INTERFACE_AND_IMPLEMENTATION_NEVER_SHARE_A_FILE,
                        SampleUsecaseImpl.class,
                        com.homa.sample.usecase.port.in.SampleUsecase.class))
                .isFalse();
    }
}
