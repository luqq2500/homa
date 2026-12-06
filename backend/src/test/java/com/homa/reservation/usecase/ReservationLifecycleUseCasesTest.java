package com.homa.reservation.usecase;

import static com.homa.reservation.domain.ReservationFixtures.at;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.ReservationCompletedIE;
import com.homa.ie.events.ReservationEndedIE;
import com.homa.kernel.Money;
import com.homa.reservation.domain.Reservation;
import com.homa.reservation.domain.Reservation.Status;
import com.homa.reservation.domain.exception.RuleViolation;
import com.homa.reservation.usecase.dto.CancellationCostRequest;
import com.homa.reservation.usecase.dto.CompletionReminderRequest;
import com.homa.reservation.usecase.dto.CustomerCancellationRequest;
import com.homa.reservation.usecase.dto.ProviderCancellationRequest;
import com.homa.reservation.usecase.dto.RequestExpiryRequest;
import com.homa.reservation.usecase.dto.ReservationAcceptanceRequest;
import com.homa.reservation.usecase.dto.ReservationCompletionRequest;
import com.homa.reservation.usecase.dto.ReservationDeclineRequest;
import com.homa.reservation.usecase.dto.ReservationWithdrawalRequest;
import com.homa.reservation.usecase.exception.MediaNotLive;
import com.homa.reservation.usecase.exception.NotYourReservation;
import com.homa.reservation.usecase.exception.ReservationNotFound;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReservationLifecycleUseCasesTest {

    private final ReservationWorld world = new ReservationWorld();

    private AcceptReservation acceptor() {
        return new AcceptReservation(world.reservationRepository, world.notifier, world.clock);
    }

    private WithdrawReservation withdrawer() {
        return new WithdrawReservation(world.reservationRepository, world.ender, world.notifier, world.clock);
    }

    private CancelReservationAsCustomer customerCanceller() {
        return new CancelReservationAsCustomer(world.reservationRepository, world.ender, world.notifier, world.clock);
    }

    private CompleteReservation completer() {
        return new CompleteReservation(world.reservationRepository, world.ender, world.liveMediaStore, world.notifier, world.clock);
    }

    private void assertFreed() {
        assertThat(world.capacities.get("kemas-home").holds()).isEmpty();
        assertThat(world.schedules.get("aisyah").booked()).isEmpty();
    }

    // ---- the provider answers a Request ---------------------------------------------------------------------

    @Test
    @Tag("RES-13")
    void acceptedReservationNotifiesCustomer() {
        world.seedRequested();

        var response = acceptor().accept(new ReservationAcceptanceRequest("kemas-home", "res-1"));

        assertThat(response.status()).isEqualTo("RESERVED");
        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.RESERVED);
        assertThat(world.reservations.get("res-1").reservedAt()).isEqualTo(at(7, 22, 0));
        assertThat(world.notices).containsExactly("customer told reserved res-1");
        assertThat(world.capacities.get("kemas-home").holds()).hasSize(1);
    }

    @Test
    @Tag("RES-14")
    void acceptanceAfterTheDeadlineIsRefusedAndChangesNothing() {
        world.seedRequested();
        world.now = at(8, 20, 0);

        assertThatThrownBy(() -> acceptor().accept(new ReservationAcceptanceRequest("kemas-home", "res-1")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("RES-14"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.REQUESTED);
        assertThat(world.notices).isEmpty();
    }

    @Test
    @Tag("PRV-7")
    void aProviderCanOnlyAnswerItsOwnReservations() {
        world.seedRequested();

        assertThatThrownBy(() -> acceptor().accept(new ReservationAcceptanceRequest("other-provider", "res-1"))).isInstanceOf(NotYourReservation.class);
        assertThatThrownBy(() -> acceptor().accept(new ReservationAcceptanceRequest("kemas-home", "unknown"))).isInstanceOf(ReservationNotFound.class);
        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.REQUESTED);
    }

    @Test
    @Tag("RES-16")
    void declinePublishesEndedWithFullRefundAndNotifiesCustomer() {
        world.seedRequested();

        var response = new DeclineReservation(world.reservationRepository, world.ender, world.notifier, world.clock)
                .decline(new ReservationDeclineRequest("kemas-home", "res-1"));

        assertThat(response.refundToCustomer()).isEqualTo(Money.ofSen(22000));
        ReservationEndedIE ended = world.onlyPublished(ReservationEndedIE.class);
        assertThat(ended.reservationId()).isEqualTo("res-1");
        assertThat(ended.status()).isEqualTo("DECLINED");
        assertThat(ended.cause()).isEqualTo("DECLINED_BY_PROVIDER");
        assertThat(ended.refundToCustomer()).isEqualTo(Money.ofSen(22000));
        assertThat(ended.earnedByProvider()).isEqualTo(Money.ofSen(0));
        assertThat(ended.endedBeforeJobStart()).isTrue();
        assertThat(ended.customerId()).isEqualTo("aisyah");
        assertThat(ended.providerId()).isEqualTo("kemas-home");
        assertThat(ended.jobTime()).isEqualTo(world.reservations.get("res-1").jobTime());
        assertThat(ended.protectionWindowEnd()).isEqualTo(at(13, 14, 0));
        assertThat(world.notices).containsExactly("customer told DECLINED res-1");
        assertFreed();
    }

    @Test
    @Tag("RES-15")
    void expiresDueRequestsAndNotifiesCustomers() {
        // Kemas Home doesn't respond by Tuesday 20:00: Aisyah gets RM220 back.
        world.seedRequested();
        ExpireRequests expirer = new ExpireRequests(world.reservationRepository, world.ender, world.notifier, world.clock);

        world.now = at(8, 19, 59);
        assertThat(expirer.expireDue(new RequestExpiryRequest()).expired()).isZero();
        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.REQUESTED);

        world.now = at(8, 20, 0);
        assertThat(expirer.expireDue(new RequestExpiryRequest()).expired()).isEqualTo(1);

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.EXPIRED);
        assertThat(world.onlyPublished(ReservationEndedIE.class).cause()).isEqualTo("EXPIRED");
        assertThat(world.notices).containsExactly("customer told EXPIRED res-1");
        assertFreed();
        assertThat(expirer.expireDue(new RequestExpiryRequest()).expired()).as("expired once").isZero();
    }

    // ---- withdrawing and cancelling ---------------------------------------------------------------------------

    @Test
    @Tag("CNL-2")
    void withdrawalPublishesEndedAndNotifiesProvider() {
        world.seedRequested();
        world.now = at(7, 21, 0);

        var response = withdrawer().withdraw(new ReservationWithdrawalRequest("aisyah", "res-1"));

        assertThat(response.refundToCustomer()).isEqualTo(Money.ofSen(22000));
        ReservationEndedIE ended = world.onlyPublished(ReservationEndedIE.class);
        assertThat(ended.status()).isEqualTo("WITHDRAWN");
        assertThat(ended.cause()).isEqualTo("WITHDRAWN_BY_CUSTOMER");
        assertThat(world.notices).containsExactly("provider told WITHDRAWN res-1");
        assertFreed();
    }

    @Test
    @Tag("CNL-3")
    void withdrawalAfterRecordedAcceptanceIsRefused() {
        world.seedRequested();
        world.now = at(7, 21, 2, 10);
        acceptor().accept(new ReservationAcceptanceRequest("kemas-home", "res-1"));
        world.now = at(7, 21, 2, 12);

        assertThatThrownBy(() -> withdrawer().withdraw(new ReservationWithdrawalRequest("aisyah", "res-1")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("CNL-2"));

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.RESERVED);
        assertThat(world.events).isEmpty();
    }

    @Test
    @Tag("CNL-2")
    void aCustomerCanOnlyWithdrawTheirOwnReservations() {
        world.seedRequested();

        assertThatThrownBy(() -> withdrawer().withdraw(new ReservationWithdrawalRequest("mei", "res-1"))).isInstanceOf(NotYourReservation.class);
    }

    @Test
    @Tag("CNL-4")
    @Tag("CNL-5")
    @Tag("CNL-6")
    void showsWhatCancellingCostsNow() {
        world.seedReserved();
        ViewCancellationCost viewer = new ViewCancellationCost(world.reservationRepository, world.clock);

        world.now = at(9, 12, 0);
        var free = viewer.view(new CancellationCostRequest("aisyah", "res-1"));
        assertThat(free.refundToCustomer()).isEqualTo(Money.ofSen(22000));
        assertThat(free.feePaidToProvider()).isEqualTo(Money.ofSen(0));

        world.now = at(11, 22, 0);
        var within24h = viewer.view(new CancellationCostRequest("aisyah", "res-1"));
        assertThat(within24h.refundToCustomer()).isEqualTo(Money.ofSen(17000));
        assertThat(within24h.feePaidToProvider()).isEqualTo(Money.ofSen(5000));

        world.now = at(12, 10, 30);
        assertThat(viewer.view(new CancellationCostRequest("aisyah", "res-1")).feePaidToProvider()).isEqualTo(Money.ofSen(7000));
        assertThat(world.reservations.get("res-1").status()).as("looking costs nothing").isEqualTo(Status.RESERVED);
        assertThatThrownBy(() -> viewer.view(new CancellationCostRequest("mei", "res-1"))).isInstanceOf(NotYourReservation.class);
    }

    @Test
    @Tag("CNL-4")
    @Tag("CNL-5")
    @Tag("CNL-6")
    void cancellationPublishesEndedWithOutcomeAndNotifiesProvider() {
        // Aisyah cancels on Friday 22:00, pays RM50 and gets RM170 back.
        world.seedReserved();
        world.now = at(11, 22, 0);

        var response = customerCanceller().cancel(new CustomerCancellationRequest("aisyah", "res-1"));

        assertThat(response.refundToCustomer()).isEqualTo(Money.ofSen(17000));
        assertThat(response.feePaidToProvider()).isEqualTo(Money.ofSen(5000));
        ReservationEndedIE ended = world.onlyPublished(ReservationEndedIE.class);
        assertThat(ended.status()).isEqualTo("CANCELLED");
        assertThat(ended.cause()).isEqualTo("CANCELLED_BY_CUSTOMER");
        assertThat(ended.refundToCustomer()).isEqualTo(Money.ofSen(17000));
        assertThat(ended.earnedByProvider()).isEqualTo(Money.ofSen(5000));
        assertThat(ended.endedBeforeJobStart()).isTrue();
        assertThat(world.notices).containsExactly("provider told CANCELLED res-1");
        assertFreed();
    }

    @Test
    @Tag("CNL-6")
    void aCancellationAfterTheJobStartIsNotEndedBeforeIt() {
        world.seedReserved();
        world.now = at(12, 10, 30);

        customerCanceller().cancel(new CustomerCancellationRequest("aisyah", "res-1"));

        assertThat(world.onlyPublished(ReservationEndedIE.class).endedBeforeJobStart()).isFalse();
    }

    @Test
    @Tag("CNL-8")
    void aCancellationAfterTheJobEndIsRefusedAndKeepsTheHelpersHeld() {
        world.seedReserved();
        world.now = at(12, 14, 0);

        assertThatThrownBy(() -> customerCanceller().cancel(new CustomerCancellationRequest("aisyah", "res-1")))
                .isInstanceOfSatisfying(RuleViolation.class, e -> assertThat(e.rule()).isEqualTo("CNL-8"));

        assertThat(world.events).isEmpty();
        assertThat(world.capacities.get("kemas-home").holds()).hasSize(1);
    }

    @Test
    @Tag("CNL-10")
    void providerCancellationPublishesFullRefundAndNotifiesCustomer() {
        // Kemas Home cancels on Friday 20:00: Aisyah gets RM220 back.
        world.seedReserved();
        world.now = at(11, 20, 0);

        var response = new CancelReservationAsProvider(world.reservationRepository, world.ender, world.notifier, world.clock)
                .cancel(new ProviderCancellationRequest("kemas-home", "res-1"));

        assertThat(response.refundToCustomer()).isEqualTo(Money.ofSen(22000));
        ReservationEndedIE ended = world.onlyPublished(ReservationEndedIE.class);
        assertThat(ended.cause()).isEqualTo("CANCELLED_BY_PROVIDER");
        assertThat(ended.refundToCustomer()).isEqualTo(Money.ofSen(22000));
        assertThat(world.notices).containsExactly("customer told provider cancelled res-1");
        assertFreed();
    }

    // ---- completion (RES-19 to RES-21) --------------------------------------------------------------------------

    @Test
    @Tag("RES-19")
    @Tag("RES-20")
    void completionPublishesCompletedAndTellsCustomerWithMedia() {
        // At 14:00 Azman uploads a photo of the kitchen and marks the reservation Completed.
        world.seedReserved();
        world.liveMedia.add("kitchen-photo");
        world.now = at(12, 14, 0);

        var response = completer().complete(new ReservationCompletionRequest("kemas-home", "res-1", List.of("kitchen-photo")));

        assertThat(response.status()).isEqualTo("COMPLETED");
        ReservationCompletedIE completed = world.onlyPublished(ReservationCompletedIE.class);
        assertThat(completed.reservationId()).isEqualTo("res-1");
        assertThat(completed.customerId()).isEqualTo("aisyah");
        assertThat(completed.providerId()).isEqualTo("kemas-home");
        assertThat(completed.total()).isEqualTo(Money.ofSen(22000));
        assertThat(completed.protectionWindowEnd()).isEqualTo(at(13, 14, 0));
        assertThat(completed.completionMedia()).containsExactly("kitchen-photo");
        assertThat(world.notices).containsExactly("customer told completed res-1 [kitchen-photo]");
        assertFreed();
    }

    @Test
    @Tag("RES-19")
    void completionWithMediaThatIsNotLiveOrBeforeTheJobEndChangesNothing() {
        world.seedReserved();
        world.liveMedia.add("live-photo");
        world.now = at(12, 14, 0);

        assertThatThrownBy(() -> completer().complete(new ReservationCompletionRequest("kemas-home", "res-1", List.of("live-photo", "library-photo"))))
                .isInstanceOf(MediaNotLive.class);
        world.now = at(12, 13, 0);
        assertThatThrownBy(() -> completer().complete(new ReservationCompletionRequest("kemas-home", "res-1", List.of("live-photo"))))
                .isInstanceOf(RuleViolation.class);

        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.RESERVED);
        assertThat(world.events).isEmpty();
        assertThat(world.notices).isEmpty();
    }

    @Test
    @Tag("RES-21")
    void remindsProviderAtJobEndAndTwoHoursLater() {
        // Kemas Home is reminded at 14:00 and 16:00.
        world.seedReserved();
        RemindToComplete reminder = new RemindToComplete(world.reservationRepository, world.notifier, world.clock);

        world.now = at(12, 13, 59);
        assertThat(reminder.remind(new CompletionReminderRequest()).reminded()).isZero();
        world.now = at(12, 14, 0);
        assertThat(reminder.remind(new CompletionReminderRequest()).reminded()).isEqualTo(1);
        assertThat(reminder.remind(new CompletionReminderRequest()).reminded()).as("once per time").isZero();
        world.now = at(12, 16, 0);
        assertThat(reminder.remind(new CompletionReminderRequest()).reminded()).isEqualTo(1);
        world.now = at(12, 18, 0);
        assertThat(reminder.remind(new CompletionReminderRequest()).reminded()).isZero();

        assertThat(world.notices).containsExactly("provider reminded res-1", "provider reminded res-1");
        assertThat(world.reservations.get("res-1").completionRemindersSent()).isEqualTo(2);
    }

    @Test
    @Tag("RES-21")
    void sendsNoReminderOnceCompleted() {
        world.seedReserved();
        world.liveMedia.add("photo");
        world.now = at(12, 14, 0);
        completer().complete(new ReservationCompletionRequest("kemas-home", "res-1", List.of("photo")));
        world.notices.clear();

        world.now = at(12, 16, 0);
        int reminded = new RemindToComplete(world.reservationRepository, world.notifier, world.clock).remind(new CompletionReminderRequest()).reminded();

        assertThat(reminded).isZero();
        assertThat(world.notices).isEmpty();
    }

    @Test
    @Tag("RES-21")
    void aReminderStillSavesTheOtherReservationsAlone() {
        Reservation reserved = world.seedReserved();
        world.now = at(12, 14, 0);

        new RemindToComplete(world.reservationRepository, world.notifier, world.clock).remind(new CompletionReminderRequest());

        assertThat(world.reservations.get("res-1").checkout()).isEqualTo(reserved.checkout());
        assertThat(world.reservations.get("res-1").status()).isEqualTo(Status.RESERVED);
    }
}
