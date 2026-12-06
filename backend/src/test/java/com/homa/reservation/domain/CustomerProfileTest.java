package com.homa.reservation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CustomerProfileTest {

    @Test
    @Tag("RES-8")
    void aCheckoutKeepsTheNameAddressCityAndArrivalNoteOfTheProfileAndNoPhone() {
        CustomerProfile profile = new CustomerProfile("aisyah", "Aisyah", "12 Jalan Salak, Salak Tinggi", "Salak Tinggi", "Guardhouse: say unit B-12-3", true);

        assertThat(profile.details()).isEqualTo(ReservationFixtures.aisyah());
    }
}
