package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.AccountReference;
import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.Helper;
import com.homa.provider.domain.HelperStatus;
import com.homa.provider.domain.PayoutAccount;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class JdbcProvidersTest {

    private final ProviderDatabase db = new ProviderDatabase();

    @Test
    @Tag("SETUP-1")
    void everyRepositoryRoundTripsItsAggregate() {
        Provider kemasHome = db.savedKemasHome();

        Provider found = db.providers.findById(kemasHome.id()).orElseThrow();

        assertThat(found.id()).isEqualTo(kemasHome.id());
        assertThat(found.name()).isEqualTo("Kemas Home");
        assertThat(found.personId()).isEqualTo(kemasHome.personId());
        assertThat(found.signInSubject()).isEqualTo(new SignInSubject(SignInProvider.GOOGLE, "google-azman"));
        assertThat(found.helpers()).isEmpty();
        assertThat(found.payoutAccount()).isEmpty();
    }

    @Test
    @Tag("SETUP-9")
    void aProviderIsFoundBySignInAccountAndOneAccountHoldsOneProvider() {
        Provider kemasHome = db.savedKemasHome();
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);

        assertThat(db.providers.findBySignInSubject(new SignInSubject(SignInProvider.GOOGLE, "google-azman")))
                .get()
                .extracting(Provider::id)
                .isEqualTo(kemasHome.id());
        assertThat(db.providers.findBySignInSubject(new SignInSubject(SignInProvider.APPLE, "google-azman"))).isEmpty();
        assertThatThrownBy(() -> db.savedProviderOf(siti, "Another Home", "google-azman"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    @Tag("TEAM-3")
    void theTeamComesBackInTheOrderItWasAddedWithEachStatus() {
        Provider kemasHome = db.savedKemasHome();
        Person siti = CheckBuilder.siti().verifiedPerson();
        Person nurul = CheckBuilder.nurul().verifiedPerson();
        db.persons.save(siti);
        db.persons.save(nurul);
        kemasHome.addHelper(nurul.id());
        kemasHome.addHelper(siti.id());
        kemasHome.providerJoinsAsHelper();
        kemasHome.deactivateHelper(siti.id());
        kemasHome.removeHelper(nurul.id());
        db.providers.save(kemasHome);

        Provider found = db.providers.findById(kemasHome.id()).orElseThrow();

        assertThat(found.helpers())
                .containsExactly(
                        new Helper(nurul.id(), HelperStatus.REMOVED),
                        new Helper(siti.id(), HelperStatus.INACTIVE),
                        new Helper(kemasHome.personId(), HelperStatus.ACTIVE));
        assertThat(found.activeHelperCount()).isEqualTo(1);
    }

    @Test
    @Tag("SETUP-7")
    void thePayoutAccountComesBackPendingOrVerified() {
        Provider kemasHome = db.savedKemasHome();
        kemasHome.changePayoutAccount(new AccountReference("acct_maybank"));
        db.providers.save(kemasHome);
        assertThat(db.providers.findById(kemasHome.id()).orElseThrow().payoutAccount())
                .contains(new PayoutAccount(new AccountReference("acct_maybank"), false));

        kemasHome.verifyPayoutAccount(new AccountReference("acct_maybank"), true);
        db.providers.save(kemasHome);
        assertThat(db.providers.findById(kemasHome.id()).orElseThrow().payoutAccount())
                .contains(new PayoutAccount(new AccountReference("acct_maybank"), true));
    }

    @Test
    @Tag("SETUP-2")
    void aProviderThatCanBeReservedStillCanAfterItIsSavedAndLoaded() {
        Provider kemasHome = db.savedKemasHome();
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        kemasHome.addHelper(siti.id());
        kemasHome.changePayoutAccount(new AccountReference("acct_maybank"));
        kemasHome.verifyPayoutAccount(new AccountReference("acct_maybank"), true);
        db.providers.save(kemasHome);

        assertThat(db.providers.findById(kemasHome.id()).orElseThrow().reservable()).isTrue();
    }

    @Test
    void providersAreFoundByIdAndAnEmptyListFindsNone() {
        Provider kemasHome = db.savedKemasHome();
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        Provider sitiHome = db.savedProviderOf(siti, "Siti Home", "google-siti");

        assertThat(db.providers.findAllById(List.of(kemasHome.id(), sitiHome.id(), ProviderId.generate())))
                .extracting(Provider::name)
                .containsExactlyInAnyOrder("Kemas Home", "Siti Home");
        assertThat(db.providers.findAllById(List.of(sitiHome.id()))).extracting(Provider::name).containsExactly("Siti Home");
        assertThat(db.providers.findAllById(List.of())).isEmpty();
    }

    @Test
    void aProviderThatIsNotSavedIsNotFound() {
        assertThat(db.providers.findById(ProviderId.generate())).isEmpty();
    }

    @Test
    @Tag("SETUP-8")
    void aClosedProviderComesBackClosedAndAnOpenOneComesBackOpen() {
        Provider kemasHome = db.savedKemasHome();
        assertThat(db.providers.findById(kemasHome.id()).orElseThrow().closed()).isFalse();

        kemasHome.close(0);
        db.providers.save(kemasHome);

        Provider found = db.providers.findById(kemasHome.id()).orElseThrow();
        assertThat(found.closed()).isTrue();
        assertThat(found.reservable()).isFalse();
    }

    @Test
    void aPersonIsOnAnOpenTeamAsTheProviderOrAsAHelperWhoWasNotRemoved() {
        Provider kemasHome = db.savedKemasHome();
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        kemasHome.addHelper(siti.id());
        db.providers.save(kemasHome);

        assertThat(db.providers.isOnAnOpenTeam(kemasHome.personId())).isTrue();
        assertThat(db.providers.isOnAnOpenTeam(siti.id())).isTrue();

        kemasHome.removeHelper(siti.id());
        db.providers.save(kemasHome);

        assertThat(db.providers.isOnAnOpenTeam(siti.id())).isFalse();
    }

    @Test
    void aPersonOnAnotherProvidersTeamIsStillOnAnOpenTeamWhenOneProviderCloses() {
        Provider kemasHome = db.savedKemasHome();
        Person siti = CheckBuilder.siti().verifiedPerson();
        db.persons.save(siti);
        Person nurul = CheckBuilder.nurul().verifiedPerson();
        db.persons.save(nurul);
        Provider another = db.savedProviderOf(nurul, "Another Home", "google-nurul");
        kemasHome.addHelper(siti.id());
        another.addHelper(siti.id());
        kemasHome.close(0);
        db.providers.save(kemasHome);
        db.providers.save(another);

        assertThat(db.providers.isOnAnOpenTeam(siti.id())).isTrue();
        assertThat(db.providers.isOnAnOpenTeam(kemasHome.personId())).isFalse();

        another.close(0);
        db.providers.save(another);

        assertThat(db.providers.isOnAnOpenTeam(siti.id())).isFalse();
    }
}
