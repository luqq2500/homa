package com.homa.architecture;

import java.util.Set;

/**
 * Who may import whom, as the dependency allowlist in the backend development plan states it. These are pure
 * functions on class names, so the rules can be tested without loading any class; {@link ArchitectureRules}
 * applies them to the real classes.
 *
 * <pre>
 * kernel            the JDK only
 * ie                kernel
 * shared            kernel, ie, frameworks
 * app               everything
 * ctx.domain        kernel, its own domain
 * ctx.usecase       kernel, ie, its own domain and usecase
 * ctx.infra         kernel, ie, shared, frameworks, its own domain, usecase and infra
 * </pre>
 *
 * A class under {@code java.} is always allowed. A context never imports another context.
 */
final class DependencyRules {

    private static final String ROOT = "com.homa.";
    private static final Set<String> MODULES = Set.of("kernel", "ie", "shared", "app");
    private static final Set<String> LAYERS = Set.of("domain", "usecase", "infra");

    private DependencyRules() {}

    /** A class's module (kernel, ie, shared, app, or a context's name) and, for a context, its layer or null. */
    record Place(String module, String layer) {

        boolean isContext() {
            return !MODULES.contains(module);
        }
    }

    static boolean isHoma(String className) {
        return className.startsWith(ROOT);
    }

    static Place placeOf(String className) {
        String[] parts = className.substring(ROOT.length()).split("\\.");
        boolean hasLayer = parts.length > 2 && LAYERS.contains(parts[1]);
        return new Place(parts[0], hasLayer ? parts[1] : null);
    }

    static boolean allows(String from, String to) {
        Place source = placeOf(from);
        if (!isHoma(to)) {
            return isJdk(to) || mayUseFrameworks(source);
        }
        Place target = placeOf(to);
        return switch (source.module()) {
            case "kernel" -> target.module().equals("kernel");
            case "ie" -> Set.of("kernel", "ie").contains(target.module());
            case "shared" -> Set.of("kernel", "ie", "shared").contains(target.module());
            case "app" -> true;
            default -> contextAllows(source, target);
        };
    }

    /** A controller may use only its own context's usecase interfaces and DTOs, and its fellow controllers. */
    static boolean controllerAllows(String controller, String to) {
        if (!isHoma(to)) {
            return true;
        }
        String own = ROOT + placeOf(controller).module() + ".";
        return to.startsWith(own + "usecase.port.in.")
                || to.startsWith(own + "usecase.dto.")
                || to.startsWith(own + "infra.transport.controller.");
    }

    private static boolean isJdk(String className) {
        // Primitives and void have no package, so they have no dot.
        return className.startsWith("java.") || !className.contains(".");
    }

    private static boolean mayUseFrameworks(Place source) {
        return switch (source.module()) {
            case "shared", "app" -> true;
            case "kernel", "ie" -> false;
            default -> "infra".equals(source.layer());
        };
    }

    private static boolean contextAllows(Place source, Place target) {
        if (source.layer() == null) {
            return false;
        }
        return switch (target.module()) {
            case "kernel" -> true;
            case "ie" -> !source.layer().equals("domain");
            case "shared" -> source.layer().equals("infra");
            case "app" -> false;
            default -> target.module().equals(source.module()) && sameContextAllows(source.layer(), target.layer());
        };
    }

    private static boolean sameContextAllows(String fromLayer, String toLayer) {
        if (toLayer == null) {
            return false;
        }
        return switch (fromLayer) {
            case "domain" -> toLayer.equals("domain");
            case "usecase" -> !toLayer.equals("infra");
            default -> true;
        };
    }
}
