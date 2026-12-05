package com.homa.provider.usecase;

import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.SupportAgent;
import com.homa.provider.usecase.dto.RevealIdentityNumberRequest;
import com.homa.provider.usecase.dto.RevealIdentityNumberResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.port.in.IdentityNumberRevealer;
import com.homa.provider.usecase.port.out.PersonRepository;
import java.time.Clock;

/** A Support agent opens a person's MyKad or MyPR number. Every view is recorded (SETUP-6). */
public final class SupportRevealIdentityNumber implements IdentityNumberRevealer {

    private final PersonRepository persons;
    private final Clock clock;

    public SupportRevealIdentityNumber(PersonRepository persons, Clock clock) {
        this.persons = persons;
        this.clock = clock;
    }

    @Override
    public RevealIdentityNumberResponse reveal(RevealIdentityNumberRequest request) {
        Person person = persons.findById(new PersonId(request.personId()))
                .orElseThrow(() -> new PersonNotFound("That person is not known"));

        IdentityNumber number = person.revealNumberTo(new SupportAgent(request.supportAgentId()), clock.instant());

        persons.save(person);
        return new RevealIdentityNumberResponse(number.digits());
    }
}
