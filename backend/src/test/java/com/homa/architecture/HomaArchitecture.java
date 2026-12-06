package com.homa.architecture;

import static com.tngtech.archunit.lang.SimpleConditionEvent.violated;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * The dependency rules of the plan (§2, §3 and §7) for any root package, so the same rules guard
 * {@code com.homa} and are proven against deliberately wrong fixtures.
 *
 * <p>Packages: {@code kernel}, {@code ie/{port,events}}, {@code shared}, {@code app}, and one root per context with
 * {@code domain}, {@code usecase} and {@code infra} inside it. Every rule allows an empty subject, because a context
 * has no classes until its slice ships.
 */
final class HomaArchitecture {

    private static final Set<String> CONTEXTS =
            Set.of("customer", "provider", "reservation", "payment", "chat", "support", "rating");
    private static final Set<String> NON_CONTEXT_ROOTS = Set.of("kernel", "ie", "shared", "app");
    private static final Set<String> LAYERS = Set.of("domain", "usecase", "infra");

    private final String root;

    HomaArchitecture(String root) {
        this.root = root;
    }

    // ---- where a class lives ------------------------------------------------------------------------------

    /** A class's package below the root: "reservation.usecase.port.in", "kernel", or empty outside the root. */
    private Optional<String> below(JavaClass c) {
        String pkg = c.getBaseComponentType().getPackageName();
        if (pkg.equals(root)) {
            return Optional.of("");
        }
        return pkg.startsWith(root + ".") ? Optional.of(pkg.substring(root.length() + 1)) : Optional.empty();
    }

    private static boolean within(String below, String prefix) {
        return below.equals(prefix) || below.startsWith(prefix + ".");
    }

    private boolean isIn(JavaClass c, String prefix) {
        return below(c).map(b -> within(b, prefix)).orElse(false);
    }

    private static boolean isJdk(JavaClass c) {
        JavaClass base = c.getBaseComponentType();
        return base.isPrimitive() || base.getName().startsWith("java.");
    }

    private Optional<String> contextOf(JavaClass c) {
        return below(c).map(b -> b.split("\\.")[0]).filter(CONTEXTS::contains);
    }

    /** The part of a context class's package after its context: "usecase.port.in" for reservation.usecase.port.in. */
    private Optional<String> insideContext(JavaClass c) {
        return contextOf(c).map(ctx -> below(c).get().substring(ctx.length())).map(s -> s.startsWith(".") ? s.substring(1) : s);
    }

    private boolean isInContextLayer(JavaClass c, String context, String layerPath) {
        return contextOf(c).filter(context::equals).isPresent()
                && insideContext(c).map(i -> within(i, layerPath)).orElse(false);
    }

    private boolean isInAnyContextLayer(JavaClass c, String layerPath) {
        return contextOf(c).isPresent() && insideContext(c).map(i -> within(i, layerPath)).orElse(false);
    }

    // ---- rule building blocks -----------------------------------------------------------------------------

    private static DescribedPredicate<JavaClass> classesThat(String description, Predicate<JavaClass> test) {
        return DescribedPredicate.describe(description, test::test);
    }

    /** Every dependency of the subject must be allowed. */
    private static ArchCondition<JavaClass> onlyDependOn(String allowed, BiPredicate<JavaClass, JavaClass> test) {
        return new ArchCondition<>("only depend on " + allowed) {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                for (Dependency d : item.getDirectDependenciesFromSelf()) {
                    JavaClass target = d.getTargetClass();
                    if (!target.getBaseComponentType().equals(item) && !test.test(item, target)) {
                        events.add(violated(d, d.getDescription()));
                    }
                }
            }
        };
    }

    /** No dependency of the subject may be forbidden. */
    private static ArchCondition<JavaClass> dependOnNothing(String forbidden, BiPredicate<JavaClass, JavaClass> test) {
        return onlyDependOn("anything but " + forbidden, (from, to) -> !test.test(from, to));
    }

    private ArchRule dependOnlyOn(String subject, Predicate<JavaClass> in, String allowed,
            BiPredicate<JavaClass, JavaClass> test) {
        return classes().that(classesThat(subject, in)).should(onlyDependOn(allowed, test)).allowEmptyShould(true);
    }

    // ---- the rules ----------------------------------------------------------------------------------------

    ArchRule kernelDependsOnNothingButTheJdk() {
        return dependOnlyOn("reside in the kernel", c -> isIn(c, "kernel"), "the JDK and the kernel",
                (from, to) -> isJdk(to) || isIn(to, "kernel"));
    }

    ArchRule domainDependsOnlyOnTheKernelAndItsOwnDomain() {
        return dependOnlyOn("reside in a domain", c -> isInAnyContextLayer(c, "domain"),
                "the JDK, the kernel and its own domain",
                (from, to) -> isJdk(to) || isIn(to, "kernel") || isInContextLayer(to, contextOf(from).orElseThrow(), "domain"));
    }

    ArchRule usecaseDependsOnlyOnItsDomainTheKernelAndEvents() {
        return dependOnlyOn("reside in a use case layer", c -> isInAnyContextLayer(c, "usecase"),
                "the JDK, the kernel, integration events and its own domain and use case layers",
                (from, to) -> isJdk(to) || isIn(to, "kernel") || isIn(to, "ie")
                        || isInContextLayer(to, contextOf(from).orElseThrow(), "domain")
                        || isInContextLayer(to, contextOf(from).orElseThrow(), "usecase"));
    }

    ArchRule controllersReachTheContextOnlyThroughPortInAndItsDtos() {
        return classes()
                .that(classesThat("reside in a controller package", c -> isInAnyContextLayer(c, "infra.transport.controller")))
                .should(dependOnNothing("a domain, a use case implementation or out-port, persistence or event code",
                        (from, to) -> isInAnyContextLayer(to, "domain")
                                || (isInAnyContextLayer(to, "usecase")
                                        && !isInAnyContextLayer(to, "usecase.port.in")
                                        && !isInAnyContextLayer(to, "usecase.dto"))
                                || isInAnyContextLayer(to, "infra.persistent")
                                || isInAnyContextLayer(to, "infra.event")))
                .allowEmptyShould(true);
    }

    ArchRule contextsTalkOnlyThroughIntegrationEvents() {
        return classes()
                .that(classesThat("reside in a context", c -> contextOf(c).isPresent()))
                .should(dependOnNothing("another context",
                        (from, to) -> contextOf(to).isPresent() && !contextOf(to).equals(contextOf(from))))
                .allowEmptyShould(true);
    }

    ArchRule integrationEventsDependOnlyOnTheKernel() {
        return dependOnlyOn("reside in the integration event contracts", c -> isIn(c, "ie"),
                "the JDK, the kernel and integration event contracts",
                (from, to) -> isJdk(to) || isIn(to, "kernel") || isIn(to, "ie"));
    }

    ArchRule integrationEventsAreRecords() {
        return classes()
                .that(classesThat("reside in ie.events", c -> isIn(c, "ie.events")))
                .should().beRecords()
                .allowEmptyShould(true);
    }

    ArchRule topLevelIntegrationEventsImplementTheEventContract() {
        return classes()
                .that(classesThat("reside in ie.events", c -> isIn(c, "ie.events"))).and().areTopLevelClasses()
                .should().beAssignableTo(root + ".ie.port.IntegrationEvent")
                .allowEmptyShould(true);
    }

    ArchRule topLevelIntegrationEventsEndWithIE() {
        return classes()
                .that(classesThat("reside in ie.events", c -> isIn(c, "ie.events"))).and().areTopLevelClasses()
                .should().haveSimpleNameEndingWith("IE")
                .allowEmptyShould(true);
    }

    ArchRule sharedModulesDoNotDependOnContexts() {
        return classes()
                .that(classesThat("reside in a shared module", c -> isIn(c, "shared")))
                .should(dependOnNothing("a context", (from, to) -> contextOf(to).isPresent()))
                .allowEmptyShould(true);
    }

    ArchRule onlyTheCompositionRootDependsOnApp() {
        return classes()
                .that(classesThat("reside outside the composition root", c -> below(c).isPresent() && !isIn(c, "app")))
                .should(dependOnNothing("the composition root", (from, to) -> isIn(to, "app")))
                .allowEmptyShould(true);
    }

    ArchRule portsAreInterfaces() {
        return classes()
                .that(classesThat("reside in port.in or port.out",
                        c -> isInAnyContextLayer(c, "usecase.port.in") || isInAnyContextLayer(c, "usecase.port.out")))
                .should().beInterfaces()
                .allowEmptyShould(true);
    }

    ArchRule packagesFollowThePlanLayout() {
        return classes()
                .that(classesThat("reside under the root", c -> below(c).isPresent()))
                .should(new ArchCondition<>("sit in kernel, ie, shared, app or a context's domain, usecase or infra") {
                    @Override
                    public void check(JavaClass item, ConditionEvents events) {
                        String below = below(item).orElseThrow();
                        String[] segments = below.isEmpty() ? new String[0] : below.split("\\.");
                        boolean known = segments.length > 0
                                && (NON_CONTEXT_ROOTS.contains(segments[0])
                                        || (CONTEXTS.contains(segments[0]) && segments.length > 1 && LAYERS.contains(segments[1])));
                        if (!known) {
                            events.add(violated(item, item.getName() + " is not in a package the plan names"));
                        }
                    }
                })
                .allowEmptyShould(true);
    }
}
