package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns an integration event into JSON for the outbox and back, so the relay can replay it later.
 *
 * <p>Events are plain records of primitives, Strings and kernel types, so they need no annotations. An old
 * payload that lacks a field added since reads with that field empty, and a field the event no longer has is
 * ignored: a replay must not fail because the event moved on.
 */
public class OutboxEventSerializer {

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public String typeOf(IntegrationEvent event) {
        return event.getClass().getName();
    }

    public String toJson(IntegrationEvent event) {
        return mapper.writeValueAsString(event);
    }

    public IntegrationEvent fromJson(String type, String json) {
        return mapper.readValue(json, eventClass(type));
    }

    private static Class<? extends IntegrationEvent> eventClass(String type) {
        try {
            return Class.forName(type).asSubclass(IntegrationEvent.class);
        } catch (ClassNotFoundException | ClassCastException e) {
            throw new IllegalStateException("The outbox holds an event of an unknown type: " + type, e);
        }
    }
}
