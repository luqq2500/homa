package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PersonRepository {

    Optional<Person> findById(PersonId id);

    /** Recognises a person Homa already knows (SETUP-6). */
    Optional<Person> findByIdentityNumber(IdentityNumber number);

    /**
     * The people who left every team at or before {@code before} and still hold their identity data: the ones that may be
     * due for purging. Whether one is due is the person's to say.
     */
    List<Person> findLeftBy(Instant before);

    void save(Person person);
}
