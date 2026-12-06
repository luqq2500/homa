package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.util.ClassUtils;

/** The integration events the outbox can carry, by the name stored with each row: the event's simple class name. */
public final class EventTypes {

    private final Map<String, Class<? extends IntegrationEvent>> byName = new LinkedHashMap<>();

    private EventTypes() {}

    @SafeVarargs
    public static EventTypes of(Class<? extends IntegrationEvent>... types) {
        EventTypes registry = new EventTypes();
        for (Class<? extends IntegrationEvent> type : types) {
            registry.register(type);
        }
        return registry;
    }

    /** Every event in the package and below it. */
    @SuppressWarnings("unchecked")
    public static EventTypes scan(String basePackage) {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(IntegrationEvent.class));
        EventTypes registry = new EventTypes();
        for (BeanDefinition candidate : scanner.findCandidateComponents(basePackage)) {
            try {
                registry.register((Class<? extends IntegrationEvent>)
                        ClassUtils.forName(candidate.getBeanClassName(), ClassUtils.getDefaultClassLoader()));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("Cannot load integration event " + candidate.getBeanClassName(), e);
            }
        }
        return registry;
    }

    String nameOf(IntegrationEvent event) {
        String name = event.getClass().getSimpleName();
        if (byName.get(name) != event.getClass()) {
            throw new IllegalArgumentException("Integration event " + event.getClass().getName() + " is not registered");
        }
        return name;
    }

    Class<? extends IntegrationEvent> typeNamed(String name) {
        Class<? extends IntegrationEvent> type = byName.get(name);
        if (type == null) {
            throw new IllegalArgumentException("No integration event is named " + name);
        }
        return type;
    }

    private void register(Class<? extends IntegrationEvent> type) {
        Class<? extends IntegrationEvent> earlier = byName.putIfAbsent(type.getSimpleName(), type);
        if (earlier != null) {
            throw new IllegalStateException(
                    "Two integration events are named " + type.getSimpleName() + ": " + earlier.getName() + " and " + type.getName());
        }
    }
}
