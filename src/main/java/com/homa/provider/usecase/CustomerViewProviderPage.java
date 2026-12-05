package com.homa.provider.usecase;

import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.dto.ProviderPageResponse;
import com.homa.provider.usecase.dto.ViewProviderPageRequest;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.in.ProviderPageViewer;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** A customer opens a provider's page: its jobs, tools, rate, travel fee and acceptance policy (FIND-2). */
public final class CustomerViewProviderPage implements ProviderPageViewer {

    private final ProviderRepository providers;
    private final OfferingRepository offerings;
    private final PersonRepository persons;

    public CustomerViewProviderPage(ProviderRepository providers, OfferingRepository offerings, PersonRepository persons) {
        this.providers = providers;
        this.offerings = offerings;
        this.persons = persons;
    }

    @Override
    public ProviderPageResponse view(ViewProviderPageRequest request) {
        ProviderId id = new ProviderId(request.providerId());
        Provider provider = providers
                .findById(id)
                .filter(Provider::reservable)
                .orElseThrow(() -> new ProviderNotFound("There is no such provider"));
        Offering offering =
                offerings.findByProviderId(id).orElseThrow(() -> new ProviderNotFound("There is no such provider"));
        return new ProviderPageResponse(
                provider.id().value(),
                persons.findById(provider.personId()).map(Person::name).orElseThrow(),
                offering.jobs(),
                offering.tools(),
                offering.hourlyRate().sen(),
                offering.travelFee().sen(),
                offering.policy().name());
    }
}
