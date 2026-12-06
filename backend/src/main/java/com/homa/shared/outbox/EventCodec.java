package com.homa.shared.outbox;

import com.homa.ie.port.IntegrationEvent;
import tools.jackson.databind.json.JsonMapper;

/** Turns an event into the JSON stored in the outbox and back. It owns its mapper so a stored row never depends on app-wide JSON settings. */
public final class EventCodec {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final EventTypes types;

    public EventCodec(EventTypes types) {
        this.types = types;
    }

    String typeOf(IntegrationEvent event) {
        return types.nameOf(event);
    }

    String toJson(IntegrationEvent event) {
        return mapper.writeValueAsString(event);
    }

    IntegrationEvent fromJson(String type, String json) {
        return mapper.readValue(json, types.typeNamed(type));
    }
}
