package com.homa.support.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.kernel.MalaysiaTime;
import com.homa.kernel.Money;
import com.homa.kernel.TimeInterval;
import com.homa.support.domain.Report.Category;
import com.homa.support.domain.Report.Outcome;
import com.homa.support.domain.Report.Side;
import com.homa.support.domain.exception.RuleViolation;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SupportDomainTest {

    private static Instant at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute).atZone(MalaysiaTime.ZONE).toInstant();
    }

    /** Aisyah's Saturday reservation of Kemas Home: its Protection Window runs from Saturday 10:00 to Sunday 14:00. */
    private static ReservationFacts saturday() {
        return ReservationFacts.requested("res-1", "aisyah", "kemas-home", new TimeInterval(at(12, 10, 0), at(12, 14, 0)), at(13, 14, 0));
    }

    private static Report fileAt(Instant now, Side filer, Category category, String description, List<String> media, boolean live) {
        return Report.file("report-1", saturday(), filer, category, description, media, live, now);
    }

    private static Report propertyDamage() {
        return fileAt(at(12, 15, 0), Side.CUSTOMER, Category.PROPERTY_DAMAGE, "Vase cracked during cleaning", List.of("vase-photo"), false);
    }

    private static void assertRefused(String rule, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo(rule));
    }

    // ---- reservation facts ---------------------------------------------------------------------------------------

    @Test
    @Tag("RES-22")
    void aReservationKnowsHowItEndedAndItsCompletionMedia() {
        ReservationFacts open = saturday();
        assertThat(open.hasEnded()).isFalse();
        assertThat(open.protectionWindow()).isEqualTo(new TimeInterval(at(12, 10, 0), at(13, 14, 0)));

        ReservationFacts completed = open.completed(List.of("kitchen-photo"));
        assertThat(completed.hasEnded()).as("completed is not ended: it can still be reported").isFalse();
        assertThat(completed.completionMedia()).containsExactly("kitchen-photo");

        for (String status : List.of("WITHDRAWN", "DECLINED", "EXPIRED", "CANCELLED")) {
            ReservationFacts ended = open.ended(status, "SOME_CAUSE", Money.ofSen(100), Money.ofSen(0));
            assertThat(ended.hasEnded()).isTrue();
            assertThat(ended.cause()).isEqualTo("SOME_CAUSE");
            assertThat(ended.refundToCustomer()).isEqualTo(Money.ofSen(100));
            assertThat(ended.earnedByProvider()).isEqualTo(Money.ofSen(0));
        }
    }

    // ---- filing a report (RPT-1 to RPT-4) ---------------------------------------------------------------------------

    @Test
    @Tag("RPT-1")
    void canBeMadeDuringProtectionWindow() {
        // Aisyah can report from Saturday 10:00 until Sunday 14:00.
        assertThat(fileAt(at(12, 10, 0), Side.CUSTOMER, Category.OTHER, "x", List.of(), false).filedAt()).isEqualTo(at(12, 10, 0));
        assertThat(fileAt(at(13, 13, 59), Side.CUSTOMER, Category.OTHER, "x", List.of(), false).isOpen()).isTrue();
        assertRefused("RPT-1", () -> fileAt(at(12, 9, 59), Side.CUSTOMER, Category.OTHER, "x", List.of(), false));
    }

    @Test
    @Tag("RPT-1")
    @Tag("Until")
    void reportAtProtectionWindowEndIsTooLate() {
        // A report at Sunday 14:00 exactly is too late.
        assertRefused("RPT-1", () -> fileAt(at(13, 14, 0), Side.CUSTOMER, Category.OTHER, "x", List.of(), false));
    }

    @Test
    @Tag("RPT-1")
    void aReservationThatEndedCannotBeReportedButACompletedOneCan() {
        ReservationFacts cancelled = saturday().ended("CANCELLED", "CANCELLED_BY_CUSTOMER", Money.ofSen(1), Money.ofSen(0));

        assertRefused("RPT-1", () -> Report.file("r", cancelled, Side.CUSTOMER, Category.OTHER, "x", List.of(), false, at(12, 11, 0)));
        assertThat(Report.file("r", saturday().completed(List.of("p")), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "x", List.of(), false, at(13, 9, 0)).isOpen()).isTrue();
    }

    @Test
    @Tag("RPT-2")
    void categoryMustBeAllowedForFiler() {
        // Provider No Show is reported by the customer, Customer No Show by the provider; the rest by both.
        Instant now = at(12, 11, 0);
        List<String> liveMedia = List.of("door-photo");

        assertRefused("RPT-2", () -> fileAt(now, Side.PROVIDER, Category.PROVIDER_NO_SHOW, "x", List.of(), false));
        assertRefused("RPT-2", () -> fileAt(now, Side.CUSTOMER, Category.CUSTOMER_NO_SHOW, "x", liveMedia, true));
        assertThat(fileAt(now, Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "x", List.of(), false).category()).isEqualTo(Category.PROVIDER_NO_SHOW);
        assertThat(fileAt(now, Side.PROVIDER, Category.CUSTOMER_NO_SHOW, "x", liveMedia, true).category()).isEqualTo(Category.CUSTOMER_NO_SHOW);
        for (Category both : List.of(Category.PROPERTY_DAMAGE, Category.SAFETY_AND_MISCONDUCT, Category.OTHER)) {
            assertThat(fileAt(now, Side.CUSTOMER, both, "x", List.of(), false).filedBy()).isEqualTo(Side.CUSTOMER);
            assertThat(fileAt(now, Side.PROVIDER, both, "x", List.of(), false).filedBy()).isEqualTo(Side.PROVIDER);
        }
    }

    @Test
    @Tag("RPT-3")
    void hasOneCategoryAndDescriptionWithOptionalMedia() {
        Report withPhoto = propertyDamage();

        assertThat(withPhoto.category()).isEqualTo(Category.PROPERTY_DAMAGE);
        assertThat(withPhoto.description()).isEqualTo("Vase cracked during cleaning");
        assertThat(withPhoto.media()).containsExactly("vase-photo");
        assertThat(withPhoto.reservationId()).isEqualTo("res-1");
        assertThat(withPhoto.customerId()).isEqualTo("aisyah");
        assertThat(withPhoto.providerId()).isEqualTo("kemas-home");
        assertThat(fileAt(at(12, 15, 0), Side.CUSTOMER, Category.OTHER, "no photo", List.of(), false).media()).isEmpty();
        assertRefused("RPT-3", () -> fileAt(at(12, 15, 0), Side.CUSTOMER, Category.OTHER, " ", List.of(), false));
        assertRefused("RPT-3", () -> fileAt(at(12, 15, 0), Side.CUSTOMER, Category.OTHER, null, List.of(), false));
    }

    @Test
    @Tag("RPT-4")
    void providerNoShowCoversNotArrivingOrLeavingBeforeJobEnd() {
        // No one arrives by 10:00, or the team leaves at 12:00: both are a Provider No Show.
        assertThat(fileAt(at(12, 10, 10), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "Nobody came", List.of(), false).category()).isEqualTo(Category.PROVIDER_NO_SHOW);
        assertThat(fileAt(at(12, 12, 0), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "They left", List.of(), false).category()).isEqualTo(Category.PROVIDER_NO_SHOW);
    }

    // ---- no-shows (RPT-5, RPT-8, RPT-9) -------------------------------------------------------------------------------

    @Test
    @Tag("RPT-5")
    void providerNoShowIsConfirmedOnlyFromReportAfterJobStart() {
        // Aisyah reports at 10:10. Kemas Home has no arrival photo, so Support confirms.
        Report report = fileAt(at(12, 10, 10), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "Nobody came", List.of(), false);

        Report confirmed = report.resolve(Outcome.NO_SHOW_CONFIRMED, at(12, 11, 0));

        assertThat(confirmed.outcomeCode()).isEqualTo("PROVIDER_NO_SHOW_CONFIRMED");
        assertThat(confirmed.isOpen()).isFalse();
        assertThat(confirmed.resolvedAt()).isEqualTo(at(12, 11, 0));
        assertRefused("RPT-1", () -> fileAt(at(12, 9, 0), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "Nobody came", List.of(), false));
    }

    @Test
    @Tag("RPT-5")
    void providerAnswersWithLiveMediaTakenAtAddress() {
        Report report = fileAt(at(12, 10, 10), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "Nobody came", List.of(), false);

        Report answered = report.answer(Side.PROVIDER, "We were at the door at 9:55", List.of("door-photo"), true, at(12, 10, 30));

        assertThat(answered.answers()).singleElement().satisfies(a -> {
            assertThat(a.by()).isEqualTo(Side.PROVIDER);
            assertThat(a.text()).isEqualTo("We were at the door at 9:55");
            assertThat(a.media()).containsExactly("door-photo");
            assertThat(a.answeredAt()).isEqualTo(at(12, 10, 30));
        });
        assertThat(answered.isOpen()).isTrue();
        assertRefused("RPT-5", () -> report.answer(Side.PROVIDER, "We came", List.of("library-photo"), false, at(12, 10, 30)));
        assertThat(report.answer(Side.PROVIDER, "We came", List.of(), false, at(12, 10, 30)).answers()).hasSize(1);
        assertRefused("RPT-5", () -> report.answer(Side.CUSTOMER, "Still nobody", List.of(), false, at(12, 10, 30)));
        assertRefused("RPT-5", () -> report.resolve(Outcome.NO_SHOW_CONFIRMED, at(12, 11, 0)).answer(Side.PROVIDER, "Late", List.of(), false, at(12, 12, 0)));
    }

    @Test
    @Tag("RPT-5")
    void theOtherSideOfAnyReportCanAnswerItWithoutLiveMedia() {
        Report report = propertyDamage();

        assertThat(report.otherSide()).isEqualTo(Side.PROVIDER);
        assertThat(report.answer(Side.PROVIDER, "It was already cracked", List.of("photo-from-library"), false, at(12, 16, 0)).answers()).hasSize(1);
        assertThat(fileAt(at(12, 15, 0), Side.PROVIDER, Category.OTHER, "x", List.of(), false).otherSide()).isEqualTo(Side.CUSTOMER);
    }

    @Test
    @Tag("RPT-8")
    void customerNoShowIsReportedByProviderAfterTeamArrived() {
        // Siti and Nurul arrive at 9:55, and no one answers the door or the chat: Azman reports at 10:10.
        Report report = fileAt(at(12, 10, 10), Side.PROVIDER, Category.CUSTOMER_NO_SHOW, "No one answered", List.of("door-photo"), true);

        assertThat(report.filedBy()).isEqualTo(Side.PROVIDER);
        assertThat(report.category()).isEqualTo(Category.CUSTOMER_NO_SHOW);
    }

    @Test
    @Tag("RPT-9")
    void customerNoShowNeedsLiveMediaAfterJobStart() {
        // At 10:10 Azman reports with Siti's photo of the door. Support confirms.
        assertRefused("RPT-9", () -> fileAt(at(12, 10, 10), Side.PROVIDER, Category.CUSTOMER_NO_SHOW, "No one answered", List.of(), true));
        assertRefused("RPT-9", () -> fileAt(at(12, 10, 10), Side.PROVIDER, Category.CUSTOMER_NO_SHOW, "No one answered", List.of("library-photo"), false));
        assertRefused("RPT-1", () -> fileAt(at(12, 9, 50), Side.PROVIDER, Category.CUSTOMER_NO_SHOW, "No one answered", List.of("door-photo"), true));

        Report confirmed = fileAt(at(12, 10, 10), Side.PROVIDER, Category.CUSTOMER_NO_SHOW, "No one answered", List.of("door-photo"), true)
                .resolve(Outcome.NO_SHOW_CONFIRMED, at(12, 11, 0));
        assertThat(confirmed.outcomeCode()).isEqualTo("CUSTOMER_NO_SHOW_CONFIRMED");
    }

    @Test
    @Tag("RPT-11")
    void otherReportResolvesWithSupportsOutcomeAndNoHomaPayment() {
        // Support helps Aisyah and Azman agree on the vase: Homa doesn't pay for property damage.
        Report resolved = propertyDamage().resolve(Outcome.RESOLVED, at(13, 9, 0));

        assertThat(resolved.outcome()).isEqualTo(Outcome.RESOLVED);
        assertThat(resolved.outcomeCode()).isEqualTo("OTHER");
        assertRefused("RPT-11", () -> propertyDamage().resolve(Outcome.NO_SHOW_CONFIRMED, at(13, 9, 0)));
        assertRefused("RPT-11", () -> propertyDamage().resolve(Outcome.NO_SHOW_NOT_CONFIRMED, at(13, 9, 0)));
        Report noShow = fileAt(at(12, 10, 10), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "x", List.of(), false);
        assertRefused("RPT-11", () -> noShow.resolve(Outcome.RESOLVED, at(13, 9, 0)));
        Report notConfirmed = noShow.resolve(Outcome.NO_SHOW_NOT_CONFIRMED, at(13, 9, 0));
        assertThat(notConfirmed.outcomeCode()).as("Reservation changes nothing when a no-show isn't confirmed").isEqualTo("OTHER");
    }

    @Test
    @Tag("SUP-5")
    void aReportIsResolvedOnce() {
        Report resolved = propertyDamage().resolve(Outcome.RESOLVED, at(13, 9, 0));

        assertRefused("SUP-5", () -> resolved.resolve(Outcome.RESOLVED, at(13, 10, 0)));
        assertThat(resolved.answers()).isEmpty();
        assertThat(resolved.media()).containsExactly("vase-photo");
    }

    // ---- cases (SUP-5, SUP-7) -----------------------------------------------------------------------------------------

    @Test
    @Tag("SUP-5")
    void reportIsResolvedByChoosingItsOutcome() {
        SupportCase opened = SupportCase.open("case-1", SupportCase.Type.REPORT, "res-1", "report-1", at(12, 10, 10));

        SupportCase resolved = opened.resolvedWith("PROVIDER_NO_SHOW_CONFIRMED");

        assertThat(resolved.outcome()).isEqualTo("PROVIDER_NO_SHOW_CONFIRMED");
        assertThat(resolved.isClosed()).isFalse();
        assertRefused("SUP-5", () -> SupportCase.open("case-2", SupportCase.Type.REFUND_FAILED, "res-1", "refund-1", at(12, 10, 10)).resolvedWith("x"));
    }

    @Test
    @Tag("SUP-7")
    void closingNeedsANote() {
        // Support closes Aisyah's case: "No live media at 10:00; full refund."
        SupportCase resolved = SupportCase.open("case-1", SupportCase.Type.REPORT, "res-1", "report-1", at(12, 10, 10)).resolvedWith("PROVIDER_NO_SHOW_CONFIRMED");

        assertRefused("SUP-7", () -> resolved.close("", at(12, 12, 0)));
        assertRefused("SUP-7", () -> resolved.close(null, at(12, 12, 0)));
        SupportCase closed = resolved.close("No live media at 10:00; full refund.", at(12, 12, 0));
        assertThat(closed.isClosed()).isTrue();
        assertThat(closed.closingNote()).isEqualTo("No live media at 10:00; full refund.");
        assertThat(closed.closedAt()).isEqualTo(at(12, 12, 0));
        assertThat(closed.outcome()).isEqualTo("PROVIDER_NO_SHOW_CONFIRMED");
    }

    @Test
    @Tag("SUP-7")
    void closedCaseOutcomeAndNoteCannotChange() {
        SupportCase closed = SupportCase.open("case-1", SupportCase.Type.REPORT, "res-1", "report-1", at(12, 10, 10)).resolvedWith("OTHER").close("Settled", at(12, 12, 0));

        assertRefused("SUP-7", () -> closed.close("A different note", at(12, 13, 0)));
        assertRefused("SUP-7", () -> closed.resolvedWith("PROVIDER_NO_SHOW_CONFIRMED"));
    }

    @Test
    @Tag("SUP-7")
    void aFailedRefundCaseClosesWithANoteAndAReportCaseOnlyOnceItsReportIsResolved() {
        SupportCase refund = SupportCase.open("case-1", SupportCase.Type.REFUND_FAILED, "res-1", "refund-1", at(11, 22, 1));
        assertThat(refund.close("Sent the RM170 by hand", at(12, 9, 0)).isClosed()).isTrue();

        SupportCase report = SupportCase.open("case-2", SupportCase.Type.REPORT, "res-1", "report-1", at(12, 10, 10));
        assertRefused("SUP-5", () -> report.close("Done", at(12, 12, 0)));
        assertThat(report.isClosed()).isFalse();
        assertThat(report.type()).isEqualTo(SupportCase.Type.REPORT);
        assertThat(report.reservationId()).isEqualTo("res-1");
        assertThat(report.subjectId()).isEqualTo("report-1");
        assertThat(report.openedAt()).isEqualTo(at(12, 10, 10));
    }

    // ---- suspension (RPT-12) ---------------------------------------------------------------------------------------------

    @Test
    @Tag("RPT-12")
    void allowedAfterCustomersReportOnProviderIsResolved() {
        // Aisyah reports Kemas Home for Safety & Misconduct. Support resolves the report and suspends Kemas Home.
        Report resolved = fileAt(at(12, 15, 0), Side.CUSTOMER, Category.SAFETY_AND_MISCONDUCT, "Rude helper", List.of(), false).resolve(Outcome.RESOLVED, at(13, 9, 0));

        Suspension suspension = Suspension.suspend("suspension-1", "kemas-home", resolved, at(13, 10, 0));

        assertThat(suspension.isActive()).isTrue();
        assertThat(suspension.providerId()).isEqualTo("kemas-home");
        assertThat(suspension.reportId()).isEqualTo("report-1");
        assertThat(suspension.suspendedAt()).isEqualTo(at(13, 10, 0));
        assertThat(suspension.liftedAt()).isNull();
    }

    @Test
    @Tag("RPT-12")
    void aSuspensionFollowsWhateverTheOutcomeOfTheReportWas() {
        Report noShowNotConfirmed = fileAt(at(12, 10, 10), Side.CUSTOMER, Category.PROVIDER_NO_SHOW, "x", List.of(), false).resolve(Outcome.NO_SHOW_NOT_CONFIRMED, at(13, 9, 0));

        assertThat(Suspension.suspend("s", "kemas-home", noShowNotConfirmed, at(13, 10, 0)).isActive()).isTrue();
    }

    @Test
    @Tag("RPT-12")
    void refusedWhileTheReportIsOpen() {
        Report open = fileAt(at(12, 15, 0), Side.CUSTOMER, Category.SAFETY_AND_MISCONDUCT, "Rude helper", List.of(), false);

        assertRefused("RPT-12", () -> Suspension.suspend("s", "kemas-home", open, at(12, 16, 0)));
    }

    @Test
    @Tag("RPT-12")
    void refusedWithoutACustomersReport() {
        // A provider's own report doesn't count; and a report about another provider doesn't either.
        Report providersReport = fileAt(at(12, 15, 0), Side.PROVIDER, Category.OTHER, "x", List.of(), false).resolve(Outcome.RESOLVED, at(13, 9, 0));
        Report customersReport = fileAt(at(12, 15, 0), Side.CUSTOMER, Category.OTHER, "x", List.of(), false).resolve(Outcome.RESOLVED, at(13, 9, 0));

        assertRefused("RPT-12", () -> Suspension.suspend("s", "kemas-home", providersReport, at(13, 10, 0)));
        assertRefused("RPT-12", () -> Suspension.suspend("s", "another-provider", customersReport, at(13, 10, 0)));
    }

    @Test
    @Tag("RPT-12")
    @Tag("SUP-6")
    void canBeLiftedAtAnyTime() {
        // Support suspends Kemas Home on Thursday and lifts it a week later.
        Report resolved = fileAt(at(12, 15, 0), Side.CUSTOMER, Category.OTHER, "x", List.of(), false).resolve(Outcome.RESOLVED, at(13, 9, 0));
        Suspension suspension = Suspension.suspend("suspension-1", "kemas-home", resolved, at(13, 10, 0));

        Suspension lifted = suspension.lift(at(13, 10, 1));

        assertThat(lifted.isActive()).isFalse();
        assertThat(lifted.liftedAt()).isEqualTo(at(13, 10, 1));
        assertThat(suspension.lift(at(20, 9, 0)).liftedAt()).isEqualTo(at(20, 9, 0));
        assertRefused("RPT-12", () -> lifted.lift(at(14, 9, 0)));
        assertThat(lifted.id()).isEqualTo("suspension-1");
        assertThat(lifted.providerId()).isEqualTo("kemas-home");
        assertThat(lifted.reportId()).isEqualTo("report-1");
        assertThat(lifted.suspendedAt()).isEqualTo(at(13, 10, 0));
    }
}
