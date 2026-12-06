package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.AZMAN;
import static com.homa.provider.usecase.ProviderWorld.GOOGLE;
import static org.assertj.core.api.Assertions.assertThat;

import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.dto.AddHelperRequest;
import com.homa.provider.usecase.dto.CloseAccountRequest;
import com.homa.provider.usecase.dto.RemoveHelperRequest;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Retention: Homa keeps the identity data of a provider and the team while they are part of it, and twelve months after. */
class PurgeDepartedIdentityDataTest {

    /** The clock starts on Monday 7 December 2026, 20:00 Malaysian time. Twelve months later is Tuesday 7 December 2027. */
    private static final Instant TWELVE_MONTHS_LATER = Instant.parse("2027-12-07T12:00:00Z");

    private final ProviderWorld world = new ProviderWorld();

    private Person person(String id) {
        return world.persons.findById(new PersonId(id)).orElseThrow();
    }

    private void theProviderRemoves(String helperId) {
        world.helperRemover.remove(new RemoveHelperRequest(GOOGLE, AZMAN, helperId));
    }

    @Test
    void departedHelperIdentityDataIsPurgedAfterTwelveMonths() {
        world.azmanOpensKemasHome();
        String departed = world.azmanAddsNurul();
        String stays = world.azmanAddsSiti();
        String departedPhoto = world.theProviderUploadsAPhotoOf(departed);
        world.photoReplacer.replace(new com.homa.provider.usecase.dto.ReplaceProfilePhotoRequest(
                ProviderWorld.GOOGLE, ProviderWorld.AZMAN, departed, departedPhoto));
        String staysPhoto = world.theProviderUploadsAPhotoOf(stays);
        world.photoReplacer.replace(new com.homa.provider.usecase.dto.ReplaceProfilePhotoRequest(
                ProviderWorld.GOOGLE, ProviderWorld.AZMAN, stays, staysPhoto));
        theProviderRemoves(departed);
        world.clockMovesTo(TWELVE_MONTHS_LATER);

        assertThat(world.purger.purge()).isEqualTo(1);
        assertThat(world.media.has(departedPhoto)).isFalse();
        assertThat(world.media.has(staysPhoto)).isTrue();

        Person purged = person(departed);
        assertThat(purged.isPurged()).isTrue();
        assertThat(purged.name()).isEqualTo(Person.REMOVED);
        assertThat(purged.identityNumber()).isEqualTo(IdentityNumber.REMOVED);
        assertThat(purged.photo().key()).isEqualTo(Person.REMOVED);
        assertThat(person(stays).isPurged()).isFalse();
        assertThat(person(stays).name()).isEqualTo("Siti");
    }

    @Test
    void identityDataIsKeptUntilTwelveMonthsAfterTheHelperLeft() {
        world.azmanOpensKemasHome();
        String departed = world.azmanAddsNurul();
        theProviderRemoves(departed);
        world.clockMovesTo(TWELVE_MONTHS_LATER.minusSeconds(1));

        assertThat(world.purger.purge()).isZero();
        assertThat(person(departed).isPurged()).isFalse();
    }

    @Test
    void aHelperWhoIsAddedBackBeforeTheTwelveMonthsAreOverIsNotPurged() {
        world.azmanOpensKemasHome();
        String departed = world.azmanAddsNurul();
        theProviderRemoves(departed);
        world.clockMovesTo(TWELVE_MONTHS_LATER.minus(Duration.ofDays(180)));
        world.verification.finished("v-nurul-again", CheckBuilder.nurul().build());
        world.helperAdder.add(new AddHelperRequest(GOOGLE, AZMAN, "v-nurul-again"));
        world.clockMovesTo(TWELVE_MONTHS_LATER.plus(Duration.ofDays(30)));

        assertThat(world.purger.purge()).isZero();
        assertThat(person(departed).isPurged()).isFalse();
        assertThat(person(departed).leftAt()).isEmpty();
    }

    @Test
    void closedProviderAndItsTeamAreUnknownToHomaTwelveMonthsAfterItClosed() {
        String provider = world.azmanOpensKemasHome().providerId();
        String helper = world.azmanAddsSiti();
        world.closer.close(new CloseAccountRequest(GOOGLE, AZMAN));
        String owner = world.providers.findById(new com.homa.provider.domain.ProviderId(provider)).orElseThrow().personId().value();

        world.clockMovesTo(TWELVE_MONTHS_LATER.minusSeconds(1));
        assertThat(world.purger.purge()).isZero();

        world.clockMovesTo(TWELVE_MONTHS_LATER);
        assertThat(world.purger.purge()).isEqualTo(2);
        assertThat(person(owner).isPurged()).isTrue();
        assertThat(person(helper).isPurged()).isTrue();
    }

    @Test
    void anOpenProvidersTeamIsNeverPurged() {
        world.azmanOpensKemasHome();
        String helper = world.azmanAddsSiti();
        world.clockMovesTo(TWELVE_MONTHS_LATER.plus(Duration.ofDays(3650)));

        assertThat(world.purger.purge()).isZero();
        assertThat(person(helper).isPurged()).isFalse();
    }

    @Test
    void aPurgedPersonIsPurgedOnlyOnce() {
        world.azmanOpensKemasHome();
        theProviderRemoves(world.azmanAddsNurul());
        world.clockMovesTo(TWELVE_MONTHS_LATER);
        world.purger.purge();

        assertThat(world.purger.purge()).isZero();
    }

    @Test
    void aLeapYearMakesTwelveMonthsLongerThanThreeHundredSixtyFiveDaysAndTheHelperIsKeptUntilTheirDate() {
        world.clockMovesTo(Instant.parse("2027-12-10T12:00:00Z"));
        world.azmanOpensKemasHome();
        String departed = world.azmanAddsNurul();
        theProviderRemoves(departed);
        world.clockMovesTo(Instant.parse("2028-12-09T12:00:00Z"));

        assertThat(world.purger.purge()).isZero();
        assertThat(person(departed).isPurged()).isFalse();

        world.clockMovesTo(Instant.parse("2028-12-10T12:00:00Z"));

        assertThat(world.purger.purge()).isEqualTo(1);
    }

    @Test
    void aHelperWhoIsStillOnAnotherProvidersTeamHasNotLeftWhenOneProviderRemovesThem() {
        world.azmanOpensKemasHome();
        String shared = world.azmanAddsSiti();
        Person nurul = CheckBuilder.nurul().verifiedPerson();
        world.persons.save(nurul);
        com.homa.provider.domain.Provider another = com.homa.provider.domain.Provider.open(
                com.homa.provider.domain.ProviderId.generate(),
                nurul,
                new com.homa.provider.domain.SignInSubject(com.homa.provider.domain.SignInProvider.GOOGLE, "google-nurul"));
        another.addHelper(new PersonId(shared));
        world.providers.save(another);

        theProviderRemoves(shared);

        assertThat(person(shared).leftAt()).isEmpty();
    }
}
