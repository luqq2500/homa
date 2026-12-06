package com.homa.support.domain;

import static com.homa.support.domain.SupportScenes.saturdayAt;
import static com.homa.support.domain.SupportScenes.theReservation;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A resolved report keeps its words and photos until twelve months after the Protection Window ends. */
class ReportRetentionTest {

    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-13T06:00:00Z");

    private static Report resolvedReport() {
        Report report = Report.file(
                theReservation(),
                Party.CUSTOMER,
                ReportCategory.PROPERTY_DAMAGE,
                "Vase cracked during cleaning",
                Optional.of(Evidence.photo("photos/vase")),
                saturdayAt(11, 0));
        report.answer(Party.PROVIDER, "It was cracked already", Optional.of(Evidence.photo("photos/crack")), saturdayAt(12, 0));
        report.resolve("Settled", saturdayAt(13, 0));
        return report;
    }

    @Test
    void aReportListsEveryPhotoItsWordsAndAnswersHold() {
        assertThat(resolvedReport().photos()).containsExactly("photos/vase", "photos/crack");
    }

    @Test
    void aReportWithoutPhotosListsNone() {
        Report report = Report.file(
                theReservation(),
                Party.CUSTOMER,
                ReportCategory.PROPERTY_DAMAGE,
                "Vase cracked during cleaning",
                Optional.empty(),
                saturdayAt(11, 0));
        report.answer(Party.PROVIDER, "It was cracked already", Optional.empty(), saturdayAt(12, 0));

        assertThat(report.photos()).isEmpty();
    }

    @Test
    void aReportThatWasClearedHoldsNoPhotos() {
        Report report = resolvedReport();
        report.anonymise(TWELVE_MONTHS_LATER, theReservation().personalDataExpiresAt());

        assertThat(report.photos()).isEmpty();
    }

    @Test
    void personalDataExpiresTwelveMonthsAfterTheProtectionWindowEnds() {
        assertThat(theReservation().personalDataExpiresAt()).isEqualTo(TWELVE_MONTHS_LATER);
    }

    @Test
    void aResolvedReportLosesItsWordsAndPhotosTwelveMonthsAfterTheWindow() {
        Report report = resolvedReport();

        assertThat(report.anonymise(TWELVE_MONTHS_LATER, theReservation().personalDataExpiresAt())).isTrue();

        assertThat(report.description()).isEqualTo(Report.REMOVED);
        assertThat(report.media()).isEmpty();
        assertThat(report.answers()).singleElement().satisfies(answer -> {
            assertThat(answer.text()).isEqualTo(Report.REMOVED);
            assertThat(answer.evidence()).isEmpty();
            assertThat(answer.by()).isEqualTo(Party.PROVIDER);
            assertThat(answer.at()).isEqualTo(saturdayAt(12, 0));
        });
        assertThat(report.category()).isEqualTo(ReportCategory.PROPERTY_DAMAGE);
        assertThat(report.resolution()).contains("Settled");
    }

    @Test
    void aResolvedReportKeepsItsWordsUntilTheTwelveMonthsAreOver() {
        Report report = resolvedReport();

        assertThat(report.anonymise(TWELVE_MONTHS_LATER.minusSeconds(1), TWELVE_MONTHS_LATER)).isFalse();
        assertThat(report.isAnonymised()).isFalse();
    }

    @Test
    void anOpenReportIsNeverClearedByTheRetention() {
        Report report = Report.file(
                theReservation(), Party.CUSTOMER, ReportCategory.OTHER, "Something else", Optional.empty(), saturdayAt(11, 0));

        assertThat(report.anonymise(TWELVE_MONTHS_LATER.plusSeconds(86_400L * 365), TWELVE_MONTHS_LATER)).isFalse();
        assertThat(report.anonymiseForDeletedCustomer()).isFalse();
        assertThat(report.description()).isEqualTo("Something else");
    }

    @Test
    void aReportIsClearedOnlyOnce() {
        Report report = resolvedReport();

        assertThat(report.anonymiseForDeletedCustomer()).isTrue();
        assertThat(report.anonymiseForDeletedCustomer()).isFalse();
        assertThat(report.anonymise(TWELVE_MONTHS_LATER, TWELVE_MONTHS_LATER)).isFalse();
    }

    @Test
    void aDeletedCustomerIsForgottenByTheReservationAndTheProviderStays() {
        ReservationFacts facts = theReservation().withDeletedCustomer();

        assertThat(facts.customerAccount()).isEqualTo(ReservationFacts.ERASED_ACCOUNT);
        assertThat(facts.providerAccount()).isEqualTo(SupportScenes.PROVIDER_ACCOUNT);
        assertThat(facts.partyOf(SupportScenes.CUSTOMER_ACCOUNT)).isEmpty();
        assertThat(facts.partyOf(SupportScenes.PROVIDER_ACCOUNT)).contains(Party.PROVIDER);
    }
}
