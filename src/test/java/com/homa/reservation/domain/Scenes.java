package com.homa.reservation.domain;

import com.homa.kernel.TimeInterval;
import com.homa.testsupport.SettableClock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

/**
 * The people and the week the Reservation tests live in. Now is Monday 7 December 2026, 20:00 in Malaysia, and
 * Saturday is the 12th.
 */
public final class Scenes {

    public static final Instant MONDAY_20_00 = SettableClock.START;
    public static final LocalDate SATURDAY = LocalDate.of(2026, 12, 12);

    private Scenes() {}

    /** Aisyah, who lives in Salak Tinggi. */
    public static HomeownerProfile aisyah() {
        return new HomeownerProfile(
                new HomeownerId("aisyah-1"),
                "GOOGLE:google-aisyah",
                new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3"),
                MONDAY_20_00);
    }

    /** Mei, who also lives in Salak Tinggi. */
    public static HomeownerProfile mei() {
        return new HomeownerProfile(
                new HomeownerId("mei-1"),
                "GOOGLE:google-mei",
                new HomeAddress("8 Jalan Cempaka 2", "Salak Tinggi", "Blue gate"),
                MONDAY_20_00);
    }

    /** Saturday at {@code hour}:{@code minute} in Malaysia. */
    public static Instant saturdayAt(int hour, int minute) {
        return MalaysiaTime.at(SATURDAY, LocalTime.of(hour, minute));
    }

    public static TimeInterval saturday(int fromHour, int toHour) {
        return new TimeInterval(saturdayAt(fromHour, 0), saturdayAt(toHour, 0));
    }

    /** Aisyah's checkout: kitchen cleaning and laundry folding, Saturday 10:00, 4 hours, 2 helpers, at Kemas Home. */
    public static Checkout aisyahsCheckout() {
        return checkout(aisyah(), ProviderTermsBuilder.kemasHome().build(), 10, 4, 2);
    }

    public static Checkout checkout(HomeownerProfile homeowner, ProviderTerms provider, int startHour, int hours, int helpers) {
        return Checkout.start(
                ReservationId.generate(),
                homeowner,
                provider,
                Set.of("kitchen cleaning", "laundry folding"),
                SATURDAY,
                LocalTime.of(startHour, 0),
                Duration.ofHours(hours),
                helpers,
                HomaValues.current(),
                MONDAY_20_00);
    }
}
