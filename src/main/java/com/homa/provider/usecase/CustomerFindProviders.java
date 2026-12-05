package com.homa.provider.usecase;

import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.usecase.dto.FindProvidersRequest;
import com.homa.provider.usecase.dto.FindProvidersResponse;
import com.homa.provider.usecase.port.in.ProviderFinder;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** A customer finds the providers that cover the city of their address and can be reserved (FIND-1). */
public final class CustomerFindProviders implements ProviderFinder {

    private final OfferingRepository offerings;
    private final ProviderRepository providers;
    private final PersonRepository persons;

    public CustomerFindProviders(OfferingRepository offerings, ProviderRepository providers, PersonRepository persons) {
        this.offerings = offerings;
        this.providers = providers;
        this.persons = persons;
    }

    @Override
    public FindProvidersResponse find(FindProvidersRequest request) {
        Map<ProviderId, Offering> covering = offerings.findByCity(request.city()).stream()
                .collect(Collectors.toMap(Offering::providerId, Function.identity()));
        List<FindProvidersResponse.Entry> found = providers.findAllById(covering.keySet()).stream()
                .filter(Provider::reservable)
                .sorted(Comparator.comparing(provider -> provider.id().value()))
                .map(provider -> entryOf(provider, covering.get(provider.id())))
                .toList();
        return new FindProvidersResponse(found);
    }

    private FindProvidersResponse.Entry entryOf(Provider provider, Offering offering) {
        return new FindProvidersResponse.Entry(
                provider.id().value(),
                persons.findById(provider.personId()).map(Person::name).orElseThrow(),
                offering.jobs(),
                offering.hourlyRate().sen(),
                offering.travelFee().sen(),
                offering.policy().name());
    }
}
