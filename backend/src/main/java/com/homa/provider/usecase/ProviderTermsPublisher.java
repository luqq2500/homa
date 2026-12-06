package com.homa.provider.usecase;

import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.Calendar;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.Team;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.out.CalendarRepository;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Tells Reservation a provider's terms after anything that shapes them changed: its offering, calendar, active helpers,
 * payout account, suspension or closure. A provider that has set no offering has no terms to show yet.
 */
public final class ProviderTermsPublisher {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final OfferingRepository offerings;
    private final CalendarRepository calendars;
    private final ProviderIEPublisher publisher;
    private final Clock clock;

    public ProviderTermsPublisher(
            ProviderRepository providers,
            TeamRepository teams,
            OfferingRepository offerings,
            CalendarRepository calendars,
            ProviderIEPublisher publisher,
            Clock clock) {
        this.providers = providers;
        this.teams = teams;
        this.offerings = offerings;
        this.calendars = calendars;
        this.publisher = publisher;
        this.clock = clock;
    }

    public void publish(String providerId) {
        Provider provider = providers.findById(providerId).orElseThrow(() -> new ProviderNotFound(providerId));
        Optional<Offering> offering = offerings.of(providerId);
        if (offering.isEmpty()) {
            return;
        }
        Team team = teams.of(providerId);
        Calendar calendar = calendars.of(providerId);
        Offering o = offering.get();
        List<ProviderTermsChangedIE.WorkingDay> workingHours = calendar.workingHours().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new ProviderTermsChangedIE.WorkingDay(e.getKey().name(), e.getValue().start().toString(), e.getValue().end().toString()))
                .toList();
        publisher.publish(new ProviderTermsChangedIE(
                UUID.randomUUID(),
                clock.instant(),
                providerId,
                provider.isReservable(team),
                o.jobs(),
                o.tools(),
                o.cities(),
                o.hourlyRate(),
                o.travelFee(),
                o.policy().name(),
                o.minimumNotice().toMinutes(),
                o.minimumHelpers(),
                o.minimumDuration().toMinutes(),
                workingHours,
                calendar.buffer().toMinutes(),
                team.activeHelpers()));
    }
}
