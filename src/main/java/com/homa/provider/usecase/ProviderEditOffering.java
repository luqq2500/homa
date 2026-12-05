package com.homa.provider.usecase;

import com.homa.kernel.Money;
import com.homa.provider.domain.AcceptancePolicy;
import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.EditOfferingRequest;
import com.homa.provider.usecase.port.in.OfferingEditor;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.PresetCatalog;
import java.time.Duration;

/** The provider sets the offering: jobs, tools, cities, rate, travel fee, acceptance policy, notice, buffer, minimums. */
public final class ProviderEditOffering implements OfferingEditor {

    private final SignedInProviders signedIn;
    private final OfferingRepository offerings;
    private final PresetCatalog presets;
    private final ProviderAnnouncer announcer;

    public ProviderEditOffering(
            SignedInProviders signedIn, OfferingRepository offerings, PresetCatalog presets, ProviderAnnouncer announcer) {
        this.signedIn = signedIn;
        this.offerings = offerings;
        this.presets = presets;
        this.announcer = announcer;
    }

    @Override
    public void edit(EditOfferingRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        Money hourlyRate = Money.ofSen(request.hourlyRateSen());
        Offering offering =
                offerings.findByProviderId(provider.id()).orElseGet(() -> Offering.start(provider.id(), hourlyRate));

        offering.choose(request.jobs(), request.tools(), request.cities(), presets.presets());
        offering.setHourlyRate(hourlyRate);
        offering.setTravelFee(Money.ofSen(request.travelFeeSen()));
        offering.acceptWith(
                AcceptancePolicy.valueOf(request.acceptancePolicy()),
                minutesOr(request.minimumNoticeMinutes(), Offering.DEFAULT_MINIMUM_NOTICE));
        offering.setBuffer(minutesOr(request.bufferMinutes(), Offering.DEFAULT_BUFFER));
        offering.setMinimums(
                request.minimumHelpers() == null ? Offering.DEFAULT_MINIMUM_HELPERS : request.minimumHelpers(),
                minutesOr(request.minimumDurationMinutes(), Offering.DEFAULT_MINIMUM_DURATION));

        offerings.save(offering);
        announcer.termsChanged(provider);
    }

    private static Duration minutesOr(Integer minutes, Duration fallback) {
        return minutes == null ? fallback : Duration.ofMinutes(minutes);
    }
}
