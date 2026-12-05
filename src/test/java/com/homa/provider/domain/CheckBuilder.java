package com.homa.provider.domain;

import java.time.Instant;
import java.time.LocalDate;

/** Builds the identity checks the tests need. The default is Azman, who passes. */
record CheckBuilder(
        boolean passed,
        String name,
        IdentityNumber number,
        LocalDate dateOfBirth,
        Residency residency,
        PhotoRef photo,
        boolean agreed,
        Instant at) {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 5);
    static final Instant NOW = Instant.parse("2026-12-05T02:00:00Z");

    static CheckBuilder azman() {
        return new CheckBuilder(
                true,
                "Azman",
                new IdentityNumber("800101-14-1234"),
                LocalDate.of(1980, 1, 1),
                Residency.CITIZEN,
                new PhotoRef("photos/azman-1"),
                true,
                NOW);
    }

    static CheckBuilder siti() {
        return new CheckBuilder(
                true,
                "Siti",
                new IdentityNumber("950310-10-5678"),
                LocalDate.of(1995, 3, 10),
                Residency.CITIZEN,
                new PhotoRef("photos/siti-1"),
                true,
                NOW);
    }

    CheckBuilder failed() {
        return new CheckBuilder(false, name, number, dateOfBirth, residency, photo, agreed, at);
    }

    CheckBuilder named(String newName) {
        return new CheckBuilder(passed, newName, number, dateOfBirth, residency, photo, agreed, at);
    }

    CheckBuilder bornOn(LocalDate newDate) {
        return new CheckBuilder(passed, name, number, newDate, residency, photo, agreed, at);
    }

    CheckBuilder residing(Residency newResidency) {
        return new CheckBuilder(passed, name, number, dateOfBirth, newResidency, photo, agreed, at);
    }

    CheckBuilder withoutAgreeingToThePrivacyNotice() {
        return new CheckBuilder(passed, name, number, dateOfBirth, residency, photo, false, at);
    }

    IdentityCheck build() {
        return new IdentityCheck(passed, name, number, dateOfBirth, residency, photo, agreed, at);
    }

    Person verifiedPerson() {
        return Person.verify(PersonId.generate(), build(), TODAY);
    }
}
