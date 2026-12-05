package com.homa.provider.usecase;

import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.WorkingDay;
import com.homa.provider.domain.WorkingHours;
import com.homa.provider.usecase.dto.SetWorkingHoursRequest;
import com.homa.provider.usecase.exception.OfferingNotSet;
import com.homa.provider.usecase.port.in.WorkingHoursSetter;
import com.homa.provider.usecase.port.out.OfferingRepository;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

/** A provider sets the days and hours it works (OFFER-4). */
public final class ProviderSetWorkingHours implements WorkingHoursSetter {

    private final SignedInProviders signedIn;
    private final OfferingRepository offerings;
    private final ProviderAnnouncer announcer;

    public ProviderSetWorkingHours(SignedInProviders signedIn, OfferingRepository offerings, ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.offerings = offerings;
        this.announcer = announcer;
    }

    @Override
    public void set(SetWorkingHoursRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        Offering offering = offerings
                .findByProviderId(provider.id())
                .orElseThrow(() -> new OfferingNotSet("Set the offering before the working hours"));
        List<WorkingDay> days = request.days().stream()
                .map(day -> new WorkingDay(
                        DayOfWeek.valueOf(day.dayOfWeek()), LocalTime.parse(day.from()), LocalTime.parse(day.to())))
                .toList();

        offering.setWorkingHours(new WorkingHours(days));

        offerings.save(offering);
        announcer.termsChanged(provider);
    }
}
