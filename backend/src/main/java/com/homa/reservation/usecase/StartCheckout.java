package com.homa.reservation.usecase;

import com.homa.ie.events.CheckoutStartedIE;
import com.homa.kernel.TimeInterval;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.HomaValues;
import com.homa.reservation.domain.ProviderCapacity;
import com.homa.reservation.usecase.dto.CheckoutStartRequest;
import com.homa.reservation.usecase.dto.CheckoutStartResponse;
import com.homa.reservation.usecase.exception.CustomerNotReady;
import com.homa.reservation.usecase.exception.ProviderNotFound;
import com.homa.reservation.usecase.port.in.CheckoutStarter;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import com.homa.reservation.usecase.port.out.CustomerProfiles;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderCapacityRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public final class StartCheckout implements CheckoutStarter {

    private final CheckoutRepository checkouts;
    private final CustomerProfiles profiles;
    private final ProviderCapacityRepository capacities;
    private final CustomerScheduleRepository schedules;
    private final ReservationIEPublisher publisher;
    private final Clock clock;

    public StartCheckout(
            CheckoutRepository checkouts,
            CustomerProfiles profiles,
            ProviderCapacityRepository capacities,
            CustomerScheduleRepository schedules,
            ReservationIEPublisher publisher,
            Clock clock) {
        this.checkouts = checkouts;
        this.profiles = profiles;
        this.capacities = capacities;
        this.schedules = schedules;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public CheckoutStartResponse start(CheckoutStartRequest request) {
        CustomerProfile profile = profiles.find(request.customerId())
                .filter(CustomerProfile::phoneVerified)
                .orElseThrow(() -> new CustomerNotReady("Customer " + request.customerId() + " must register and verify their phone first"));
        ProviderCapacity capacity = capacities.find(request.providerId())
                .orElseThrow(() -> new ProviderNotFound("There is no provider " + request.providerId()));
        Instant now = clock.instant();
        TimeInterval jobTime = new TimeInterval(request.startTime(), request.startTime().plus(Duration.ofMinutes(request.durationMinutes())));
        schedules.of(request.customerId()).requireFree(jobTime);

        HomaValues values = HomaValues.current();
        Checkout checkout = Checkout.start(UUID.randomUUID().toString(), profile.details(), capacity.terms(), request.jobs(), jobTime, request.helpers(), capacity, now, values);
        checkouts.save(checkout);
        publisher.publish(new CheckoutStartedIE(
                UUID.randomUUID(), now, checkout.id(), request.customerId(), request.providerId(), checkout.total(), values.platformFeeBasisPoints()));
        return new CheckoutStartResponse(checkout.id(), checkout.hoursFee(), checkout.terms().travelFee(), checkout.total(), checkout.baseCancellationFee());
    }
}
