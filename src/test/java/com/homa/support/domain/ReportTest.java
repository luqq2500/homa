package com.homa.support.domain;

import static com.homa.support.domain.SupportScenes.saturdayAt;
import static com.homa.support.domain.SupportScenes.sundayAt;
import static com.homa.support.domain.SupportScenes.theReservation;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.support.domain.exception.SupportRuleViolation;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Reports about the standard reservation: Saturday 10:00 to 14:00, with a Protection Window until Sunday 14:00. */
class ReportTest {

    private static final Evidence DOOR_PHOTO = Evidence.photoAt("photos/door.jpg", new Location(2.9, 101.7));

    private static Report file(Party filer, ReportCategory category, String description, Instant at) {
        return Report.file(theReservation(), filer, category, description, Optional.empty(), at);
    }

    private static Report customerReport(Instant at) {
        return file(Party.CUSTOMER, ReportCategory.PROPERTY_DAMAGE, "Vase cracked during cleaning", at);
    }

    // When a report can be made

    @Test
    @Tag("REPORT-1")
    void reportBeforeTheJobStartIsRefused() {
        assertThatThrownBy(() -> customerReport(saturdayAt(9, 59)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A report can be made from the job start until the Protection Window ends");
        assertThat(customerReport(saturdayAt(10, 0)).status()).isEqualTo(ReportStatus.OPEN);
    }

    @Test
    @Tag("REPORT-1")
    void reportAtTheEndOfTheProtectionWindowIsRefused() {
        assertThat(customerReport(sundayAt(13, 59)).filedAt()).isEqualTo(sundayAt(13, 59));
        assertThatThrownBy(() -> customerReport(sundayAt(14, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A report can be made from the job start until the Protection Window ends");
    }

    @Test
    @Tag("REPORT-1")
    void aReservationThatEndedBeforeItsJobIsNotReportableAtAnyTimeOfTheJob() {
        assertThat(theReservation().reportableAt(saturdayAt(10, 30))).isTrue();
        assertThat(theReservation().endedBeforeTheJob().reportableAt(saturdayAt(10, 30))).isFalse();
    }

    @Test
    @Tag("REPORT-1")
    void reservationEndedBeforeItsStartCannotBeReported() {
        ReservationFacts withdrawn = theReservation().endedBeforeTheJob();

        assertThatThrownBy(() -> Report.file(
                        withdrawn, Party.CUSTOMER, ReportCategory.OTHER, "Anything", Optional.empty(), saturdayAt(11, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("This reservation ended before the job started, so there is nothing to report");
    }

    // Who can file which category

    @Test
    @Tag("REPORT-2")
    void customerCannotFileACustomerNoShow() {
        assertThatThrownBy(() -> file(Party.CUSTOMER, ReportCategory.CUSTOMER_NO_SHOW, "Nobody was home", saturdayAt(10, 10)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A customer cannot report a Customer No Show");
    }

    @Test
    @Tag("REPORT-2")
    void providerCannotFileAProviderNoShow() {
        assertThatThrownBy(() -> file(Party.PROVIDER, ReportCategory.PROVIDER_NO_SHOW, "We came", saturdayAt(10, 10)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A provider cannot report a Provider No Show");
    }

    @Test
    @Tag("REPORT-2")
    void bothPartiesCanFileDamageMisconductAndOther() {
        for (Party party : Party.values()) {
            for (ReportCategory category :
                    List.of(ReportCategory.PROPERTY_DAMAGE, ReportCategory.SAFETY_AND_MISCONDUCT, ReportCategory.OTHER)) {
                Report report = file(party, category, "Something happened", saturdayAt(12, 0));

                assertThat(report.filer()).isEqualTo(party);
                assertThat(report.category()).isEqualTo(category);
            }
        }
    }

    @Test
    @Tag("REPORT-2")
    void theCustomerFilesAProviderNoShowAndTheProviderACustomerNoShow() {
        Report byCustomer = file(Party.CUSTOMER, ReportCategory.PROVIDER_NO_SHOW, "Nobody came", saturdayAt(10, 10));
        Report byProvider = Report.file(
                theReservation(), Party.PROVIDER, ReportCategory.CUSTOMER_NO_SHOW, "Nobody answered",
                Optional.of(DOOR_PHOTO), saturdayAt(10, 10));

        assertThat(byCustomer.category().noShow()).isTrue();
        assertThat(byProvider.category().noShow()).isTrue();
        assertThat(ReportCategory.OTHER.noShow()).isFalse();
    }

    // What a report holds

    @Test
    @Tag("REPORT-3")
    void reportNeedsOneCategoryAndADescription() {
        assertThatThrownBy(() -> file(Party.CUSTOMER, null, "Vase cracked", saturdayAt(12, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A report needs a category");
        assertThatThrownBy(() -> file(Party.CUSTOMER, ReportCategory.PROPERTY_DAMAGE, null, saturdayAt(12, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A report needs a description");
        assertThatThrownBy(() -> file(Party.CUSTOMER, ReportCategory.PROPERTY_DAMAGE, "   ", saturdayAt(12, 0)))
                .isInstanceOf(SupportRuleViolation.class);

        Report withoutMedia = file(Party.CUSTOMER, ReportCategory.PROPERTY_DAMAGE, "  Vase cracked during cleaning ", saturdayAt(12, 0));
        Report withMedia = Report.file(
                theReservation(), Party.CUSTOMER, ReportCategory.PROPERTY_DAMAGE, "Vase cracked during cleaning",
                Optional.of(Evidence.photo("photos/vase.jpg")), saturdayAt(12, 0));

        assertThat(withoutMedia.description()).isEqualTo("Vase cracked during cleaning");
        assertThat(withoutMedia.media()).isEmpty();
        assertThat(withMedia.media()).contains(Evidence.photo("photos/vase.jpg"));
    }

    @Test
    @Tag("REPORT-4")
    void providerNoShowCoversNoArrivalAndLeavingEarly() {
        Report noArrival = file(Party.CUSTOMER, ReportCategory.PROVIDER_NO_SHOW, "Nobody came", saturdayAt(10, 10));
        Report leftEarly = file(Party.CUSTOMER, ReportCategory.PROVIDER_NO_SHOW, "The team left at 12:00", saturdayAt(12, 0));

        assertThat(noArrival.status()).isEqualTo(ReportStatus.OPEN);
        assertThat(leftEarly.status()).isEqualTo(ReportStatus.OPEN);
    }

    @Test
    @Tag("REPORT-8")
    void customerNoShowNeedsAPhotoAndLocation() {
        assertThatThrownBy(() -> file(Party.PROVIDER, ReportCategory.CUSTOMER_NO_SHOW, "Nobody answered", saturdayAt(10, 10)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A Customer No Show needs a photo taken at the address and its location");
        assertThatThrownBy(() -> Report.file(
                        theReservation(), Party.PROVIDER, ReportCategory.CUSTOMER_NO_SHOW, "Nobody answered",
                        Optional.of(Evidence.photo("photos/door.jpg")), saturdayAt(10, 10)))
                .isInstanceOf(SupportRuleViolation.class);

        Report report = Report.file(
                theReservation(), Party.PROVIDER, ReportCategory.CUSTOMER_NO_SHOW, "Nobody answered",
                Optional.of(DOOR_PHOTO), saturdayAt(10, 10));

        assertThat(report.media()).contains(DOOR_PHOTO);
    }

    // Answers

    @Test
    @Tag("REPORT-5")
    void providerCanAnswerAProviderNoShowWithPhotoAndLocation() {
        Report report = file(Party.CUSTOMER, ReportCategory.PROVIDER_NO_SHOW, "Nobody came", saturdayAt(10, 10));

        report.answer(Party.PROVIDER, "We were at the door at 9:55", Optional.of(DOOR_PHOTO), saturdayAt(10, 30));

        assertThat(report.answers()).hasSize(1);
        Answer answer = report.answers().get(0);
        assertThat(answer.by()).isEqualTo(Party.PROVIDER);
        assertThat(answer.text()).isEqualTo("We were at the door at 9:55");
        assertThat(answer.evidence()).contains(DOOR_PHOTO);
        assertThat(answer.at()).isEqualTo(saturdayAt(10, 30));
    }

    @Test
    @Tag("REPORT-5")
    void eitherSideCanAnswerAReport() {
        Report byProvider = Report.file(
                theReservation(), Party.PROVIDER, ReportCategory.CUSTOMER_NO_SHOW, "Nobody answered",
                Optional.of(DOOR_PHOTO), saturdayAt(10, 10));
        Report byCustomer = file(Party.CUSTOMER, ReportCategory.PROPERTY_DAMAGE, "Vase cracked", saturdayAt(12, 0));

        byProvider.answer(Party.CUSTOMER, "I was in the garden", Optional.empty(), saturdayAt(10, 40));
        byCustomer.answer(Party.PROVIDER, "It was already cracked", Optional.empty(), saturdayAt(13, 0));

        assertThat(byProvider.answers()).extracting(Answer::by).containsExactly(Party.CUSTOMER);
        assertThat(byCustomer.answers()).extracting(Answer::by).containsExactly(Party.PROVIDER);
    }

    @Test
    @Tag("REPORT-5")
    void aReportIsAnsweredByTheOtherSideWithWords() {
        Report report = customerReport(saturdayAt(12, 0));

        assertThatThrownBy(() -> report.answer(Party.CUSTOMER, "More words", Optional.empty(), saturdayAt(12, 5)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("A report is answered by the other side");
        assertThatThrownBy(() -> report.answer(Party.PROVIDER, "  ", Optional.empty(), saturdayAt(12, 5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // Resolving

    @Test
    @Tag("REPORT-9")
    void supportResolvesAnOtherReportCaseByCase() {
        Report report = file(Party.CUSTOMER, ReportCategory.OTHER, "The helpers left a mess", saturdayAt(13, 0));

        report.resolve("  Helped both sides agree ", sundayAt(9, 0));

        assertThat(report.status()).isEqualTo(ReportStatus.RESOLVED);
        assertThat(report.resolution()).contains("Helped both sides agree");
        assertThat(report.resolvedAt()).contains(sundayAt(9, 0));
        assertThatThrownBy(() -> report.resolve("Again", sundayAt(10, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("Only an open report can be resolved. This one is Resolved");
        assertThatThrownBy(() -> report.answer(Party.PROVIDER, "Late", Optional.empty(), sundayAt(10, 0)))
                .isInstanceOf(SupportRuleViolation.class);
    }

    @Test
    @Tag("REPORT-9")
    void aResolutionSaysHowTheReportWasSettled() {
        Report report = customerReport(saturdayAt(12, 0));

        assertThatThrownBy(() -> report.resolve(" ", sundayAt(9, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("Say how the report was resolved");
        assertThatThrownBy(() -> report.resolve(null, sundayAt(9, 0))).isInstanceOf(SupportRuleViolation.class);
    }

    @Test
    @Tag("REPORT-5")
    @Tag("REPORT-8")
    void confirmingANoShowResolvesTheReportAndNamesTheSideThatDidNotCome() {
        Report providerNoShow = file(Party.CUSTOMER, ReportCategory.PROVIDER_NO_SHOW, "Nobody came", saturdayAt(10, 10));
        Report customerNoShow = Report.file(
                theReservation(), Party.PROVIDER, ReportCategory.CUSTOMER_NO_SHOW, "Nobody answered",
                Optional.of(DOOR_PHOTO), saturdayAt(10, 10));

        assertThat(providerNoShow.confirmNoShow(saturdayAt(10, 30))).isEqualTo(Party.PROVIDER);
        assertThat(customerNoShow.confirmNoShow(saturdayAt(10, 30))).isEqualTo(Party.CUSTOMER);
        assertThat(providerNoShow.status()).isEqualTo(ReportStatus.RESOLVED);
        assertThat(providerNoShow.resolution()).contains("Confirmed");
        assertThatThrownBy(() -> providerNoShow.confirmNoShow(saturdayAt(10, 40))).isInstanceOf(SupportRuleViolation.class);
    }

    @Test
    @Tag("REPORT-9")
    void onlyANoShowCanBeConfirmed() {
        Report report = customerReport(saturdayAt(12, 0));

        assertThatThrownBy(() -> report.confirmNoShow(sundayAt(9, 0)))
                .isInstanceOf(SupportRuleViolation.class)
                .hasMessage("Only a no-show can be confirmed. This report is Property Damage");
        assertThat(report.status()).isEqualTo(ReportStatus.OPEN);
    }

    @Test
    @Tag("REPORT-2")
    void aStoredReportComesBackAsItWas() {
        Report report = file(Party.CUSTOMER, ReportCategory.PROPERTY_DAMAGE, "Vase cracked", saturdayAt(12, 0));
        report.answer(Party.PROVIDER, "It was cracked", Optional.empty(), saturdayAt(13, 0));
        report.resolve("Settled", sundayAt(9, 0));

        Report restored = Report.restore(
                report.id(), report.reservationId(), report.filer(), report.category(), report.description(),
                report.media(), report.answers(), report.filedAt(), report.status(), "Settled", sundayAt(9, 0), 3);

        assertThat(restored.id()).isEqualTo(report.id());
        assertThat(restored.answers()).isEqualTo(report.answers());
        assertThat(restored.status()).isEqualTo(ReportStatus.RESOLVED);
        assertThat(restored.version()).isEqualTo(3);
    }
}
