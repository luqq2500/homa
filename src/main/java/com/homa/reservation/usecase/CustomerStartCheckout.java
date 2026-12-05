package com.homa.reservation.usecase;

import com.homa.ie.events.CheckoutStartedIE;
import com.homa.reservation.domain.Checkout;
import com.homa.reservation.domain.CustomerProfile;
import com.homa.reservation.domain.HomaValues;
import com.homa.reservation.domain.ProviderId;
import com.homa.reservation.domain.ProviderTerms;
import com.homa.reservation.domain.ReservationId;
import com.homa.reservation.usecase.dto.StartCheckoutRequest;
import com.homa.reservation.usecase.dto.StartCheckoutResponse;
import com.homa.reservation.usecase.exception.CustomerNotRegistered;
import com.homa.reservation.usecase.exception.ProviderNotFound;
import com.homa.reservation.usecase.port.in.CheckoutStarter;
import com.homa.reservation.usecase.port.out.CheckoutRepository;
import com.homa.reservation.usecase.port.out.CustomerProfileRepository;
import com.homa.reservation.usecase.port.out.CustomerScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderScheduleRepository;
import com.homa.reservation.usecase.port.out.ProviderTermsRepository;
import com.homa.reservation.usecase.port.out.ReservationIEPublisher;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

/**
 * A customer picks a provider's jobs, a time and the helpers, and sees the Total to pay (RES-3 to RES-7, RES-9 to
 * RES-11). The checkout keeps the terms it was priced against and holds no time until the payment is confirmed.
 */
public final class CustomerStartCheckout implements CheckoutStarter {

    private final CustomerProfileRepository customers;
    private final ProviderTermsRepository providers;
    private final ProviderScheduleRepository providerSchedules;
    private final CustomerScheduleRepository customerSchedules;
    private final CheckoutRepository checkouts;
    private final ReservationIEPublisher publisher;
    private final Clock clock;

    public CustomerStartCheckout(
            CustomerProfileRepository customers,
            ProviderTermsRepository providers,
            ProviderScheduleRepository providerSchedules,
            CustomerScheduleRepository customerSchedules,
            CheckoutRepository checkouts,
            ReservationIEPublisher publisher,
            Clock clock) {
        this.customers = customers;
        this.providers = providers;
        this.providerSchedules = providerSchedules;
        this.customerSchedules = customerSchedules;
        this.checkouts = checkouts;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public StartCheckoutResponse startCheckout(StartCheckoutRequest request) {
        CustomerProfile customer = customers.findByAccount(request.account())
                .orElseThrow(() -> new CustomerNotRegistered("Register as a customer before you reserve"));
        ProviderTerms provider = providers.find(new ProviderId(request.providerId()))
                .orElseThrow(() -> new ProviderNotFound("There is no provider " + request.providerId()));
        Checkout checkout = Checkout.start(
                ReservationId.generate(),
                customer,
                provider,
                request.jobs(),
                request.date(),
                request.startTime(),
                Duration.ofMinutes(request.minutes()),
                request.helpers(),
                HomaValues.current(),
                clock.instant());
        providerSchedules.load(provider.id()).ensureFree(checkout.job(), provider.buffer());
        customerSchedules.load(customer.id()).ensureFree(checkout.job());
        checkouts.save(checkout);
        publisher.publish(new CheckoutStartedIE(
                UUID.randomUUID().toString(),
                clock.instant(),
                checkout.id().value(),
                customer.id().value(),
                customer.account(),
                checkout.total()));
        return new StartCheckoutResponse(
                checkout.id().value(), checkout.total().sen(), checkout.job().start(), checkout.job().end());
    }
}
