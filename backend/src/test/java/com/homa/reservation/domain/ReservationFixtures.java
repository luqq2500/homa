package com.homa.reservation.domain;

import com.homa.kernel.MalaysiaTime;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * The Features page's Example setup, as the Reservation context sees it. December 2026: Monday is the 7th, Tuesday the 8th,
 * Wednesday the 9th, Friday the 11th, Saturday the 12th and Sunday the 13th. All times are Malaysian time.
 */
public final class ReservationFixtures {

    public static final HomaValues VALUES = HomaValues.current();

    private ReservationFixtures() {}

    /** A moment on a day of December 2026, in Malaysian time. */
    public static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(MalaysiaTime.ZONE).toInstant();
    }

    public static Instant at(int day, int hour, int minute, int second) {
        return at(day, hour, minute).plusSeconds(second);
    }

    public static final Instant MONDAY_20_00 = at(7, 20, 0);
    public static final TimeInterval SATURDAY_10_TO_14 = new TimeInterval(at(12, 10, 0), at(12, 14, 0));

    public static Map<DayOfWeek, DailyHours> mondayToSaturday() {
        Map<DayOfWeek, DailyHours> hours = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.SUNDAY) {
                hours.put(day, new DailyHours(LocalTime.of(8, 0), LocalTime.of(18, 0)));
            }
        }
        return hours;
    }

    /** Kemas Home: RM25 per helper per hour, RM20 travel, Request, 2 hours' notice, Mon-Sat 8:00-18:00, 30-minute buffer, Siti and Nurul. */
    public static ProviderTerms kemasHome() {
        return terms("kemas-home", AcceptancePolicy.REQUEST, 2500, 2000, 2, 1);
    }

    public static ProviderTerms terms(String id, AcceptancePolicy policy, long rateSen, long travelSen, int activeHelpers, int minimumHelpers) {
        return new ProviderTerms(
                id,
                true,
                Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"),
                Set.of("vacuum"),
                Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya"),
                Money.ofSen(rateSen),
                Money.ofSen(travelSen),
                policy,
                Duration.ofHours(2),
                minimumHelpers,
                Duration.ofHours(1),
                mondayToSaturday(),
                Duration.ofMinutes(30),
                activeHelpers);
    }

    public static CustomerDetails aisyah() {
        return new CustomerDetails("aisyah", "Aisyah", "12 Jalan Salak, Salak Tinggi", "Salak Tinggi", "Guardhouse: say unit B-12-3");
    }

    /** Aisyah, from Salak Tinggi, starts the standard reservation at Monday 19:58: Saturday 10:00-14:00, 2 helpers. */
    public static Checkout standardCheckout() {
        return Checkout.start("res-1", aisyah(), kemasHome(), Set.of("kitchen cleaning", "laundry folding"), SATURDAY_10_TO_14, 2,
                ProviderCapacity.of(kemasHome()), at(7, 19, 58), VALUES);
    }

    /** Requested at Monday 20:00. */
    public static Reservation requested() {
        return Reservation.requested(standardCheckout(), MONDAY_20_00);
    }

    /** Accepted at Monday 22:00. */
    public static Reservation reserved() {
        return requested().accept(at(7, 22, 0));
    }

    public static Checkout checkoutWith(ProviderTerms terms, TimeInterval jobTime, int helpers, Instant now) {
        return Checkout.start("res-x", aisyah(), terms, Set.of("kitchen cleaning"), jobTime, helpers, ProviderCapacity.of(terms), now, VALUES);
    }
}
