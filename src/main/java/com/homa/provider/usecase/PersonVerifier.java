package com.homa.provider.usecase;

import com.homa.provider.domain.IdentityCheck;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.port.out.IdentityVerificationService;
import com.homa.provider.usecase.port.out.PersonRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

/**
 * Turns a finished identity verification into a verified person. The number recognises a person Homa already
 * knows, who is verified again instead of becoming a second person (SETUP-6, TEAM-4).
 */
public final class PersonVerifier {

    private static final ZoneId MALAYSIA = ZoneId.of("Asia/Kuala_Lumpur");

    private final IdentityVerificationService verification;
    private final PersonRepository persons;
    private final Clock clock;

    public PersonVerifier(IdentityVerificationService verification, PersonRepository persons, Clock clock) {
        this.verification = verification;
        this.persons = persons;
        this.clock = clock;
    }

    Person verify(String verificationId) {
        IdentityCheck check = verification.check(verificationId);
        LocalDate today = LocalDate.now(clock.withZone(MALAYSIA));
        // A check that did not pass has no number. Person.verify turns it down.
        Optional<Person> known = check.passed() ? persons.findByIdentityNumber(check.number()) : Optional.empty();
        Person person = known
                .map(recognised -> {
                    recognised.verifyAgain(check, today);
                    return recognised;
                })
                .orElseGet(() -> Person.verify(PersonId.generate(), check, today));
        persons.save(person);
        return person;
    }
}
