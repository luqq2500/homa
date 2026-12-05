package com.homa.provider.usecase;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.ProviderCalendarSyncedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.PayoutAccount;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Tells the other contexts what changed in a provider, through its integration events. */
public final class ProviderAnnouncer {

    private final OfferingRepository offerings;
    private final ProviderIEPublisher publisher;
    private final Clock clock;

    public ProviderAnnouncer(OfferingRepository offerings, ProviderIEPublisher publisher, Clock clock) {
        this.offerings = offerings;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** A provider with no offering yet has no terms to tell. */
    public void termsChanged(Provider provider) {
        offerings.findByProviderId(provider.id()).ifPresent(offering -> publisher.publish(terms(provider, offering)));
    }

    void calendarSynced(CalendarSync sync) {
        publisher.publish(new ProviderCalendarSyncedIE(newId(), clock.instant(), sync.providerId().value(), sync.busy()));
    }

    void payoutAccountChanged(Provider provider) {
        PayoutAccount account = provider.payoutAccount().orElseThrow();
        publisher.publish(new PayoutAccountChangedIE(
                newId(), clock.instant(), provider.id().value(), account.reference().value(), account.verified()));
    }

    private ProviderTermsChangedIE terms(Provider provider, Offering offering) {
        List<ProviderTermsChangedIE.WorkingDay> workingHours = offering
                .workingHours()
                .map(hours -> hours.days().stream()
                        .map(day -> new ProviderTermsChangedIE.WorkingDay(
                                day.day().name(), day.from().toString(), day.to().toString()))
                        .toList())
                .orElse(List.of());
        return new ProviderTermsChangedIE(
                newId(),
                clock.instant(),
                provider.id().value(),
                provider.signInSubject().accountKey(),
                provider.reservable(),
                offering.jobs(),
                offering.tools(),
                offering.cities(),
                offering.hourlyRate(),
                offering.travelFee(),
                offering.policy().name(),
                offering.minimumNotice().toMinutes(),
                offering.buffer().toMinutes(),
                offering.minimumHelpers(),
                offering.minimumDuration().toMinutes(),
                workingHours,
                provider.activeHelperCount());
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }
}
