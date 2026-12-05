package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.testsupport.SampleCreatedIE;
import com.homa.testsupport.SettableClock;
import org.junit.jupiter.api.Test;

class OutboxEventSerializerTest {

    private final OutboxEventSerializer serializer = new OutboxEventSerializer();
    private final SampleCreatedIE event = SampleCreatedIE.of("event-1", SettableClock.START);

    @Test
    void anEventIsWrittenUnderItsClassName() {
        assertThat(serializer.typeOf(event)).isEqualTo("com.homa.testsupport.SampleCreatedIE");
    }

    @Test
    void anEventReadsBackEqualToWhatWasWritten() {
        String json = serializer.toJson(event);

        assertThat(serializer.fromJson(serializer.typeOf(event), json)).isEqualTo(event);
    }

    @Test
    void kernelTypesAreWrittenAsPlainData() {
        assertThat(serializer.toJson(event))
                .contains("\"eventId\":\"event-1\"")
                .contains("\"occurredAt\":\"2026-12-07T12:00:00Z\"")
                .contains("\"amount\":{\"sen\":22000}");
    }

    @Test
    void aPayloadWithAFieldTheEventNoLongerHasStillReads() {
        String json = serializer.toJson(event).replace("{", "{\"retiredField\":1,");

        assertThat(serializer.fromJson(serializer.typeOf(event), json)).isEqualTo(event);
    }

    @Test
    void aPayloadWithoutAFieldAddedSinceReadsWithThatFieldEmpty() {
        String json = serializer.toJson(event).replaceAll(",\"window\":\\{[^}]*}}", "}");

        SampleCreatedIE read = (SampleCreatedIE) serializer.fromJson(serializer.typeOf(event), json);

        assertThat(read.window()).isNull();
        assertThat(read.eventId()).isEqualTo("event-1");
    }

    @Test
    void aTypeThatDoesNotExistIsRefused() {
        assertThatThrownBy(() -> serializer.fromJson("com.homa.Missing", "{}"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The outbox holds an event of an unknown type: com.homa.Missing");
    }

    @Test
    void aTypeThatIsNotAnIntegrationEventIsRefused() {
        assertThatThrownBy(() -> serializer.fromJson("java.lang.String", "\"text\""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The outbox holds an event of an unknown type: java.lang.String");
    }
}
