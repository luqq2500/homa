package com.homa.provider.domain;

import java.time.LocalDate;
import java.util.Set;

/** The Features page's Example setup, as the Provider context sees it: Kemas Home, Azman, Siti and Nurul. */
final class ProviderFixtures {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

    static final Presets PRESETS = new Presets(
            Set.of("kitchen cleaning", "laundry folding", "bathroom cleaning"),
            Set.of("vacuum", "ladder"),
            Set.of("Salak Tinggi", "Cyberjaya", "Putrajaya", "Shah Alam"));

    private ProviderFixtures() {}

    static VerifiedIdentity identity(String name, String number, LocalDate dateOfBirth, Residency residency) {
        return new VerifiedIdentity(name, number, dateOfBirth, residency, "face-" + name.toLowerCase(), TODAY.minusDays(2));
    }

    static VerifiedIdentity azmanIdentity() {
        return identity("Azman", "850312-14-5551", LocalDate.of(1985, 3, 12), Residency.CITIZEN);
    }

    static VerifiedIdentity sitiIdentity() {
        return identity("Siti", "970101-14-1234", LocalDate.of(1997, 1, 1), Residency.CITIZEN);
    }

    static VerifiedIdentity nurulIdentity() {
        return identity("Nurul", "000202-14-4321", LocalDate.of(2000, 2, 2), Residency.PERMANENT_RESIDENT);
    }

    static Person azman() {
        return Person.owner("p-azman", azmanIdentity(), TODAY);
    }

    static Person siti() {
        return Person.helper("p-siti", sitiIdentity(), true, TODAY);
    }

    static Person nurul() {
        return Person.helper("p-nurul", nurulIdentity(), true, TODAY);
    }

    static Team sitiAndNurul() {
        return Team.empty().add(siti()).add(nurul());
    }

    static Provider kemasHome() {
        return Provider.open("kemas-home", "google|azman", azman());
    }

    static Provider kemasHomeWithVerifiedPayout() {
        return kemasHome().changePayoutAccount("bank-1").payoutAccountChecked("bank-1", true);
    }
}
