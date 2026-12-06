package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EventCodecTest {

    private final EventCodec codec = new EventCodec(EventTypes.of(SomethingHappenedIE.class));

    @Test
    void anEventKeepsItsIdTimeAndMoneyThroughTheOutbox() {
        SomethingHappenedIE event = SomethingHappenedIE.of("A transfer of RM185.90");

        String type = codec.typeOf(event);
        String json = codec.toJson(event);

        assertThat(codec.fromJson(type, json)).isEqualTo(event);
    }

    @Test
    void theStoredPayloadReadsAsPlainJson() {
        String json = codec.toJson(SomethingHappenedIE.of("paid"));

        assertThat(json).contains("\"what\":\"paid\"").contains("\"sen\":18590").contains("2026-12-12T02:00:00Z");
    }
}
