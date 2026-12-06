package com.homa.shared.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class EventTypesTest {

    @Test
    void anEventIsNamedByItsSimpleClassName() {
        EventTypes types = EventTypes.of(SomethingHappenedIE.class);

        assertThat(types.nameOf(SomethingHappenedIE.of("x"))).isEqualTo("SomethingHappenedIE");
        assertThat(types.typeNamed("SomethingHappenedIE")).isEqualTo(SomethingHappenedIE.class);
    }

    @Test
    void scanningAPackageFindsItsEventsAndNothingElse() {
        EventTypes types = EventTypes.scan("com.homa.shared.outbox");

        assertThat(types.typeNamed("SomethingHappenedIE")).isEqualTo(SomethingHappenedIE.class);
        assertThatThrownBy(() -> types.typeNamed("EventTypes")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anEventNobodyRegisteredIsRefused() {
        EventTypes types = EventTypes.of();

        assertThatThrownBy(() -> types.nameOf(SomethingHappenedIE.of("x")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not registered");
    }

    @Test
    void aTypeNameNobodyRegisteredIsRefused() {
        assertThatThrownBy(() -> EventTypes.of().typeNamed("GoneIE"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("GoneIE");
    }

    @Test
    void twoEventsWithTheSameNameAreRefusedBecauseTheOutboxStoresOnlyTheName() {
        assertThatThrownBy(() -> EventTypes.of(SomethingHappenedIE.class, SomethingHappenedIE.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Two integration events are named SomethingHappenedIE");
    }
}
