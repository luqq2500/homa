package com.homa.provider.usecase;

import com.homa.provider.domain.Person;
import com.homa.provider.usecase.port.in.IdentityDataPurger;
import com.homa.provider.usecase.port.out.PersonRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Twelve months after a helper was removed, or the provider closed, the identity data of the people who left is
 * removed: their name, number and photos (Compliance).
 */
public final class PurgeDepartedIdentityData implements IdentityDataPurger {

    /** No one is due before they left a year ago: twelve months is at least 365 days. */
    private static final Duration SHORTEST_RETENTION = Duration.ofDays(365);

    private final PersonRepository persons;
    private final Clock clock;

    public PurgeDepartedIdentityData(PersonRepository persons, Clock clock) {
        this.persons = persons;
        this.clock = clock;
    }

    @Override
    public int purge() {
        Instant now = clock.instant();
        int purged = 0;
        for (Person person : persons.findLeftBy(now.minus(SHORTEST_RETENTION))) {
            if (person.purge(now)) {
                persons.save(person);
                purged++;
            }
        }
        return purged;
    }
}
