package com.homa.provider.usecase;

import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.port.out.PersonRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class InMemoryPersons implements PersonRepository {

    private final Map<PersonId, Person> stored = new LinkedHashMap<>();

    @Override
    public Optional<Person> findById(PersonId id) {
        return Optional.ofNullable(stored.get(id)).map(InMemoryPersons::copy);
    }

    @Override
    public Optional<Person> findByIdentityNumber(IdentityNumber number) {
        Objects.requireNonNull(number, "number"); // the real store cannot look up no number either
        return stored.values().stream()
                .filter(person -> person.identityNumber().equals(number))
                .findFirst()
                .map(InMemoryPersons::copy);
    }

    @Override
    public java.util.List<Person> findLeftBy(java.time.Instant before) {
        return stored.values().stream()
                .filter(person -> !person.isPurged())
                .filter(person -> person.leftAt().filter(at -> !at.isAfter(before)).isPresent())
                .map(InMemoryPersons::copy)
                .toList();
    }

    @Override
    public void save(Person person) {
        stored.put(person.id(), copy(person));
    }

    int count() {
        return stored.size();
    }

    private static Person copy(Person p) {
        return Person.restore(
                p.id(),
                p.name(),
                p.identityNumber(),
                p.verifiedAt(),
                p.privacyNoticeAgreedAt(),
                p.photo(),
                p.pendingPhoto().orElse(null),
                p.numberViews(),
                p.leftAt().orElse(null),
                p.purgedAt().orElse(null));
    }
}
