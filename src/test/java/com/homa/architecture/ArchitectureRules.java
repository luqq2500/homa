package com.homa.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.Source;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.function.BiPredicate;

/** The architecture rules, applied by {@link ArchitectureTest} to Homa's classes. */
final class ArchitectureRules {

    private ArchitectureRules() {}

    static final ArchRule DEPENDENCIES_POINT_INWARD = classes()
            .that()
            .resideInAPackage("com.homa..")
            .should(onlyDependOn("what their module and layer may import", DependencyRules::allows))
            .because("kernel, ie, domain and usecase must not know about frameworks, infra or other contexts")
            .allowEmptyShould(true);

    static final ArchRule KERNEL_IMPORTS_ONLY_THE_JDK = dependenciesOf("com.homa.kernel..");

    static final ArchRule IE_IMPORTS_ONLY_KERNEL = dependenciesOf("com.homa.ie..");

    static final ArchRule DOMAIN_IMPORTS_ONLY_KERNEL = dependenciesOf("com.homa.(*).domain..");

    static final ArchRule USECASE_IMPORTS_NO_INFRA_OR_FRAMEWORK = dependenciesOf("com.homa.(*).usecase..");

    static final ArchRule NO_CONTEXT_IMPORTS_ANOTHER = classes()
            .that()
            .resideInAPackage("com.homa..")
            .should(new ArchCondition<JavaClass>("not depend on another context") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    DependencyRules.Place from = DependencyRules.placeOf(item.getName());
                    for (Dependency dependency : item.getDirectDependenciesFromSelf()) {
                        String target = dependency.getTargetClass().getBaseComponentType().getName();
                        if (from.isContext()
                                && DependencyRules.isHoma(target)
                                && DependencyRules.placeOf(target).isContext()
                                && !DependencyRules.placeOf(target).module().equals(from.module())) {
                            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                        }
                    }
                }
            })
            .allowEmptyShould(true);

    static final ArchRule EVERY_CONTEXT_CLASS_IS_IN_A_LAYER = classes()
            .that()
            .resideInAPackage("com.homa..")
            .should(new ArchCondition<JavaClass>("live in the domain, usecase or infra layer of a context") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    DependencyRules.Place place = DependencyRules.placeOf(item.getName());
                    if (place.isContext() && place.layer() == null) {
                        events.add(SimpleConditionEvent.violated(
                                item, item.getName() + " is in context " + place.module() + " but in no layer"));
                    }
                }
            })
            .allowEmptyShould(true);

    static final ArchRule CONTROLLERS_DEPEND_ONLY_ON_PORT_IN_AND_DTO = classes()
            .that()
            .resideInAPackage("..infra.transport.controller..")
            .should(onlyDependOn("their context's usecase port/in and dto", DependencyRules::controllerAllows))
            .allowEmptyShould(true);

    static final ArchRule IE_HANDLERS_ARE_IMPLEMENTED_IN_USECASE_IE = classes()
            .that()
            .areNotInterfaces()
            .and()
            .implement(JavaClass.Predicates.simpleNameEndingWith("IEHandler"))
            .should()
            .resideInAPackage("..usecase.ie..")
            .allowEmptyShould(true);

    static final ArchRule INTERFACE_AND_IMPLEMENTATION_NEVER_SHARE_A_FILE = classes()
            .should(new ArchCondition<JavaClass>("not share a source file with an interface they implement") {
                @Override
                public void check(JavaClass item, ConditionEvents events) {
                    for (JavaClass implemented : item.getRawInterfaces()) {
                        if (sameFile(item, implemented)) {
                            events.add(SimpleConditionEvent.violated(
                                    item, item.getName() + " implements " + implemented.getName() + " in the same file"));
                        }
                    }
                }
            })
            .allowEmptyShould(true);

    /** The classes under {@code packageIdentifier} keep to what their module and layer may import. */
    private static ArchRule dependenciesOf(String packageIdentifier) {
        return classes()
                .that()
                .resideInAPackage(packageIdentifier)
                .should(onlyDependOn("what their module and layer may import", DependencyRules::allows))
                .allowEmptyShould(true);
    }

    private static ArchCondition<JavaClass> onlyDependOn(String description, BiPredicate<String, String> allows) {
        return new ArchCondition<>("only depend on " + description) {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (Dependency dependency : item.getDirectDependenciesFromSelf()) {
                    String target = dependency.getTargetClass().getBaseComponentType().getName();
                    if (!allows.test(item.getName(), target)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean sameFile(JavaClass first, JavaClass second) {
        DescribedPredicate<JavaClass> samePackage = DescribedPredicate.describe(
                "in the same package", other -> other.getPackageName().equals(first.getPackageName()));
        return samePackage.test(second)
                && first.getSource().flatMap(Source::getFileName).isPresent()
                && first.getSource()
                        .flatMap(Source::getFileName)
                        .equals(second.getSource().flatMap(Source::getFileName));
    }
}
