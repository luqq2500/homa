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

/** The owner sets the days and hours the provider works (OFFER-4). */
public final class OwnerSetWorkingHours implements WorkingHoursSetter {

    private final SignedInOwners owners;
    private final OfferingRepository offerings;
    private final ProviderAnnouncer announcer;

    public OwnerSetWorkingHours(SignedInOwners owners, OfferingRepository offerings, ProviderAnnouncer announcer) {
        this.owners = owners;
        this.offerings = offerings;
        this.announcer = announcer;
    }

    @Override
    public void set(SetWorkingHoursRequest request) {
        Provider provider = owners.providerOf(request.signInProvider(), request.signInSubject());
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
