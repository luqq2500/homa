package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import java.util.Optional;

public interface PersonRepository {

    Optional<Person> findById(PersonId id);

    /** Recognises a person Homa already knows (SETUP-6). */
    Optional<Person> findByIdentityNumber(IdentityNumber number);

    void save(Person person);
}
