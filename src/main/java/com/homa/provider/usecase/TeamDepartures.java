package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.port.out.PersonRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.time.Clock;

/**
 * Notes that a person may have left: when they are on no open team any more, the twelve months Homa keeps their identity
 * data begin (Compliance: retention). A person still on another provider's team has not left.
 */
final class TeamDepartures {

    private final PersonRepository persons;
    private final ProviderRepository providers;
    private final Clock clock;

    TeamDepartures(PersonRepository persons, ProviderRepository providers, Clock clock) {
        this.persons = persons;
        this.providers = providers;
        this.clock = clock;
    }

    void mayHaveLeft(PersonId id) {
        if (providers.isOnAnOpenTeam(id)) {
            return;
        }
        persons.findById(id).ifPresent(person -> {
            person.leaves(clock.instant());
            persons.save(person);
        });
    }
}
