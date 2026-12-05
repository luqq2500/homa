package com.homa.reservation.domain;

import static com.homa.reservation.domain.Scenes.MONDAY_20_00;
import static com.homa.reservation.domain.Scenes.SATURDAY;
import static com.homa.reservation.domain.Scenes.aisyah;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.exception.ReservationRuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CheckoutTest {

    private static final ProviderTerms KEMAS_HOME = ProviderTermsBuilder.kemasHome().build();
    private static final Set<String> KITCHEN_AND_LAUNDRY = Set.of("kitchen cleaning", "laundry folding");

    private static Checkout checkout(
            ProviderTerms provider, Set<String> jobs, LocalTime start, Duration length, int helpers, Instant now) {
        return Checkout.start(
                ReservationId.generate(), aisyah(), provider, jobs, SATURDAY, start, length, helpers,
                HomaValues.current(), now);
    }

    private static Checkout kitchenAt(ProviderTerms provider, LocalTime start, Duration length, int helpers, Instant now) {
        return checkout(provider, KITCHEN_AND_LAUNDRY, start, length, helpers, now);
    }

    @Test
    @Tag("RES-3")
    void checkoutNeedsDateStartHoursHelpersAndAddress() {
        Checkout checkout = Scenes.aisyahsCheckout();

        assertThat(checkout.jobs()).containsExactlyInAnyOrder("kitchen cleaning", "laundry folding");
        assertThat(checkout.job()).isEqualTo(Scenes.saturday(10, 14));
        assertThat(checkout.terms().helpers()).isEqualTo(2);
        assertThat(checkout.customerId()).isEqualTo(aisyah().id());
        assertThat(checkout.providerId()).isEqualTo(KEMAS_HOME.id());
        assertThat(checkout.startedAt()).isEqualTo(MONDAY_20_00);
    }

    @Test
    @Tag("RES-3")
    void theJobTimeIsReadInMalaysianTimeSoTenInTheMorningIsTwoInTheMorningInUtc() {
        Checkout checkout = Scenes.aisyahsCheckout();

        assertThat(checkout.job().start()).isEqualTo(Instant.parse("2026-12-12T02:00:00Z"));
        assertThat(checkout.job().end()).isEqualTo(Instant.parse("2026-12-12T06:00:00Z"));
    }

    @Test
    @Tag("RES-3")
    void theJobIsAtTheAddressOnTheCustomersProfile() {
        assertThat(Scenes.aisyahsCheckout().address())
                .isEqualTo(new HomeAddress("12 Jalan Salak 3", "Salak Tinggi", "Guardhouse: say unit B-12-3"));
    }

    @Test
    @Tag("RES-3")
    void checkoutNeedsAtLeastOneOfTheProvidersJobs() {
        assertThatThrownBy(() -> checkout(KEMAS_HOME, Set.of(), LocalTime.of(10, 0), Duration.ofHours(4), 2, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Choose at least one job");
    }

    @Test
    @Tag("RES-3")
    void checkoutRefusesAJobTheProviderDoesNotOffer() {
        assertThatThrownBy(() -> checkout(
                        KEMAS_HOME,
                        Set.of("kitchen cleaning", "window cleaning", "carpet shampoo"),
                        LocalTime.of(10, 0),
                        Duration.ofHours(4),
                        2,
                        MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider does not offer carpet shampoo, window cleaning");
    }

    @Test
    @Tag("FIND-1")
    @Tag("SETUP-2")
    void checkoutForAnUnreservableProviderIsRefused() {
        assertThatThrownBy(() -> kitchenAt(
                        ProviderTermsBuilder.kemasHome().notReservable().build(),
                        LocalTime.of(10, 0), Duration.ofHours(4), 2, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider cannot be reserved right now");
    }

    @Test
    @Tag("FIND-1")
    void checkoutForAnUncoveredCityIsRefused() {
        ProviderTerms cyberjayaOnly = ProviderTermsBuilder.kemasHome().serving("Cyberjaya").build();

        assertThatThrownBy(() -> kitchenAt(cyberjayaOnly, LocalTime.of(10, 0), Duration.ofHours(4), 2, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider does not serve Salak Tinggi");
    }

    @Test
    @Tag("RES-5")
    void startEarlierThanMinimumNoticeIsRefused() {
        Instant saturdaySeven = Scenes.saturdayAt(7, 0);

        Checkout atNine = kitchenAt(KEMAS_HOME, LocalTime.of(9, 0), Duration.ofHours(2), 1, saturdaySeven);

        assertThat(atNine.job().start()).isEqualTo(Scenes.saturdayAt(9, 0));
        assertThatThrownBy(() -> kitchenAt(KEMAS_HOME, LocalTime.of(8, 45), Duration.ofHours(2), 1, saturdaySeven))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider needs at least 120 minutes of notice");
    }

    @Test
    @Tag("RES-5")
    void anInstantProviderThatAsksForOneHourNoticeTakesAReservationAnHourAhead() {
        ProviderTerms instant = ProviderTermsBuilder.kemasHome().instant().minimumNotice(Duration.ofHours(1)).build();

        Checkout checkout = kitchenAt(instant, LocalTime.of(10, 0), Duration.ofHours(2), 1, Scenes.saturdayAt(9, 0));

        assertThat(checkout.job().start()).isEqualTo(Scenes.saturdayAt(10, 0));
        assertThatThrownBy(() -> kitchenAt(instant, LocalTime.of(10, 0), Duration.ofHours(2), 1, Scenes.saturdayAt(9, 1)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider needs at least 60 minutes of notice");
    }

    @Test
    @Tag("RES-6")
    void durationMustBeInFifteenMinuteSteps() {
        Checkout ok = kitchenAt(KEMAS_HOME, LocalTime.of(10, 0), Duration.ofMinutes(75), 1, MONDAY_20_00);

        assertThat(ok.job().duration()).isEqualTo(Duration.ofMinutes(75));
        assertThatThrownBy(() -> kitchenAt(KEMAS_HOME, LocalTime.of(10, 0), Duration.ofMinutes(70), 1, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("A reservation lasts a whole number of 15-minute steps");
    }

    @Test
    @Tag("RES-6")
    @Tag("OFFER-9")
    void reservationShorterThanProviderMinimumDurationIsRefused() {
        ProviderTerms threeHours = ProviderTermsBuilder.kemasHome().minimumDuration(Duration.ofHours(3)).build();

        assertThatThrownBy(() -> kitchenAt(threeHours, LocalTime.of(10, 0), Duration.ofHours(2), 1, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider takes reservations of at least 180 minutes");
        assertThatThrownBy(() -> kitchenAt(KEMAS_HOME, LocalTime.of(10, 0), Duration.ofMinutes(45), 1, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider takes reservations of at least 60 minutes");
    }

    @Test
    @Tag("RES-18")
    @Tag("OFFER-9")
    void helpersBelowProviderMinimumAreRefused() {
        ProviderTerms atLeastTwo = ProviderTermsBuilder.kemasHome().minimumHelpers(2).build();

        assertThatThrownBy(() -> kitchenAt(atLeastTwo, LocalTime.of(10, 0), Duration.ofHours(4), 1, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The fewest helpers this provider sends is 2");
        assertThat(kitchenAt(atLeastTwo, LocalTime.of(10, 0), Duration.ofHours(4), 2, MONDAY_20_00).terms().helpers())
                .isEqualTo(2);
    }

    @Test
    @Tag("RES-6")
    void aProviderThatOnlyTakesDeepCleaningAsksForThreeHoursAndTwoHelpers() {
        ProviderTerms deepCleaning =
                ProviderTermsBuilder.kemasHome().minimumDuration(Duration.ofHours(3)).minimumHelpers(2).build();

        assertThatThrownBy(() -> kitchenAt(deepCleaning, LocalTime.of(10, 0), Duration.ofHours(2), 2, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("This provider takes reservations of at least 180 minutes");
        assertThatThrownBy(() -> kitchenAt(deepCleaning, LocalTime.of(10, 0), Duration.ofHours(3), 1, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The fewest helpers this provider sends is 2");
        assertThat(kitchenAt(deepCleaning, LocalTime.of(10, 0), Duration.ofHours(3), 2, MONDAY_20_00).total())
                .isEqualTo(Money.ofRinggit(170));
    }

    @Test
    @Tag("RES-6")
    void aMinimumLengthIsStatedInMinutes() {
        ProviderTerms longJobs = ProviderTermsBuilder.kemasHome()
                .minimumDuration(Duration.ofMinutes(90)).build();
        ProviderTerms quarterHour = ProviderTermsBuilder.kemasHome()
                .minimumDuration(Duration.ofMinutes(75)).build();

        assertThatThrownBy(() -> kitchenAt(longJobs, LocalTime.of(10, 0), Duration.ofHours(1), 1, MONDAY_20_00))
                .hasMessage("This provider takes reservations of at least 90 minutes");
        assertThatThrownBy(() -> kitchenAt(quarterHour, LocalTime.of(10, 0), Duration.ofHours(1), 1, MONDAY_20_00))
                .hasMessage("This provider takes reservations of at least 75 minutes");
    }

    @Test
    @Tag("RES-7")
    void totalIsTwoHundredTwentyRinggit() {
        assertThat(Scenes.aisyahsCheckout().total()).isEqualTo(Money.ofRinggit(220));
    }

    @Test
    @Tag("RES-7")
    @Tag("PAID-5")
    void oneHourFifteenWithOneHelperTotalsFiftyOneTwentyFive() {
        Checkout oneHelperOneHourFifteen = kitchenAt(KEMAS_HOME, LocalTime.of(10, 0), Duration.ofMinutes(75), 1, MONDAY_20_00);

        assertThat(oneHelperOneHourFifteen.total()).isEqualTo(Money.ofSen(5125));
        assertThat(oneHelperOneHourFifteen.terms().hoursFee(Duration.ofMinutes(75))).isEqualTo(Money.ofSen(3125));
    }

    @Test
    @Tag("RES-7")
    void everyHelperIsPaidTheHourlyRateForEveryHour() {
        assertThat(Scenes.checkout(aisyah(), KEMAS_HOME, 10, 3, 1).total()).isEqualTo(Money.ofRinggit(95));
        assertThat(Scenes.checkout(aisyah(), KEMAS_HOME, 10, 3, 2).total()).isEqualTo(Money.ofRinggit(170));
    }

    @Test
    @Tag("RES-18")
    @Tag("JOB-1")
    void threeHelpersAreRefusedWhenOnlyTwoAreActive() {
        assertThat(kitchenAt(KEMAS_HOME, LocalTime.of(10, 0), Duration.ofHours(4), 1, MONDAY_20_00).terms().helpers())
                .isEqualTo(1);
        assertThat(kitchenAt(KEMAS_HOME, LocalTime.of(10, 0), Duration.ofHours(4), 2, MONDAY_20_00).terms().helpers())
                .isEqualTo(2);
        assertThatThrownBy(() -> kitchenAt(KEMAS_HOME, LocalTime.of(10, 0), Duration.ofHours(4), 3, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The most helpers this provider can send is 2");
    }

    @Test
    @Tag("RES-18")
    void aReservationNeedsAtLeastOneHelperEvenWhenTheProviderAsksForNone() {
        ProviderTerms noMinimum = ProviderTermsBuilder.kemasHome().minimumHelpers(0).build();

        assertThatThrownBy(() -> kitchenAt(noMinimum, LocalTime.of(10, 0), Duration.ofHours(4), 0, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The fewest helpers this provider sends is 1");
    }

    @Test
    @Tag("RES-18")
    void onlyActiveHelpersCountSoADeactivatedHelperLowersWhatTheCustomerCanChoose() {
        ProviderTerms nurulOnLeave = ProviderTermsBuilder.kemasHome().activeHelpers(1).build();

        assertThatThrownBy(() -> kitchenAt(nurulOnLeave, LocalTime.of(10, 0), Duration.ofHours(4), 2, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("The most helpers this provider can send is 1");
    }

    @Test
    @Tag("RES-9")
    void theCheckoutKeepsTheTermsItWasPricedAtEvenWhenTheProviderRaisesItsRate() {
        Checkout aisyahsCheckout = Scenes.aisyahsCheckout();

        ProviderTerms raised = ProviderTermsBuilder.kemasHome().rate(Money.ofRinggit(30)).build();
        Checkout laterCheckout = Scenes.checkout(aisyah(), raised, 10, 4, 2);

        assertThat(aisyahsCheckout.terms().hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(aisyahsCheckout.total()).isEqualTo(Money.ofRinggit(220));
        assertThat(laterCheckout.total()).isEqualTo(Money.ofRinggit(260));
    }

    @Test
    @Tag("RES-9")
    void theCheckoutKeepsTheProvidersTermsAndHomasValuesAsTheyWere() {
        ReservationTerms terms = Scenes.aisyahsCheckout().terms();

        assertThat(terms.hourlyRate()).isEqualTo(Money.ofRinggit(25));
        assertThat(terms.travelFee()).isEqualTo(Money.ofRinggit(20));
        assertThat(terms.acceptancePolicy()).isEqualTo(AcceptancePolicy.REQUEST);
        assertThat(terms.minimumNotice()).isEqualTo(Duration.ofHours(2));
        assertThat(terms.buffer()).isEqualTo(Duration.ofMinutes(30));
        assertThat(terms.homa()).isEqualTo(HomaValues.current());
    }

    @Test
    @Tag("RES-9")
    void theCheckoutKeepsTheAddressShownAtCheckoutWhenTheCustomerMovesHouseAfterwards() {
        Checkout atCheckout = Scenes.aisyahsCheckout();

        CustomerProfile movedToCyberjaya = new CustomerProfile(
                aisyah().id(), aisyah().account(), new HomeAddress("1 Jalan Baru", "Cyberjaya", "Gate B"), MONDAY_20_00);
        Checkout afterMoving = Scenes.checkout(movedToCyberjaya, KEMAS_HOME, 10, 4, 2);

        assertThat(atCheckout.address().city()).isEqualTo("Salak Tinggi");
        assertThat(afterMoving.address().city()).isEqualTo("Cyberjaya");
    }

    @Test
    @Tag("RES-3")
    void aCheckoutRestoredFromStorageIsTheSameCheckout() {
        Checkout checkout = Scenes.aisyahsCheckout();

        Checkout restored = Checkout.restore(
                checkout.id(), checkout.customerId(), checkout.providerId(), checkout.jobs(), checkout.job(),
                checkout.address(), checkout.terms(), checkout.total(), checkout.startedAt());

        assertThat(restored).usingRecursiveComparison().isEqualTo(checkout);
    }

    @Test
    @Tag("RES-3")
    void aCheckoutNeedsEveryPartOfTheBooking() {
        Checkout ok = Scenes.aisyahsCheckout();
        TimeInterval job = ok.job();

        assertThatThrownBy(() -> Checkout.restore(ok.id(), ok.customerId(), ok.providerId(), Set.of(), job,
                        ok.address(), ok.terms(), ok.total(), ok.startedAt()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A reservation has at least one job");
    }

    @Test
    void aReservationDateCanBeAnyDayAndTheLengthTheStartTimeDecidesTheEnd() {
        Checkout checkout = Checkout.start(
                ReservationId.generate(), aisyah(), KEMAS_HOME, KITCHEN_AND_LAUNDRY, LocalDate.of(2026, 12, 14),
                LocalTime.of(8, 0), Duration.ofHours(2), 1, HomaValues.current(), MONDAY_20_00);

        assertThat(checkout.job().start()).isEqualTo(Instant.parse("2026-12-14T00:00:00Z"));
        assertThat(checkout.job().end()).isEqualTo(Instant.parse("2026-12-14T02:00:00Z"));
    }

    @Test
    @Tag("RES-3")
    void aCheckoutWithoutADateOrAStartTimeIsNotStarted() {
        assertThatThrownBy(() -> Checkout.start(
                        ReservationId.generate(), aisyah(), KEMAS_HOME, KITCHEN_AND_LAUNDRY, null,
                        LocalTime.of(10, 0), Duration.ofHours(4), 2, HomaValues.current(), MONDAY_20_00))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The date is required");
        assertThatThrownBy(() -> Checkout.start(
                        ReservationId.generate(), aisyah(), KEMAS_HOME, KITCHEN_AND_LAUNDRY, SATURDAY,
                        null, Duration.ofHours(4), 2, HomaValues.current(), MONDAY_20_00))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("The start time is required");
    }

    @Test
    @Tag("RES-3")
    void aCheckoutThatNamesNoJobsAtAllIsAskedToChooseOne() {
        assertThatThrownBy(() -> checkout(KEMAS_HOME, null, LocalTime.of(10, 0), Duration.ofHours(4), 2, MONDAY_20_00))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasMessage("Choose at least one job");
    }
}
