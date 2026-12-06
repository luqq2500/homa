package com.homa.provider.usecase;

import static com.homa.provider.usecase.ProviderWorld.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.ie.events.PayoutAccountChangedIE;
import com.homa.ie.events.ProviderTermsChangedIE;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.Residency;
import com.homa.provider.domain.exception.RuleViolation;
import com.homa.provider.usecase.dto.FacePhotoRequest;
import com.homa.provider.usecase.dto.OwnerVerificationRequest;
import com.homa.provider.usecase.dto.PayoutAccountRequest;
import com.homa.provider.usecase.dto.PayoutAccountResponse;
import com.homa.provider.usecase.dto.ProviderActionRequest;
import com.homa.provider.usecase.dto.ProviderSignInRequest;
import com.homa.provider.usecase.exception.IdentityCheckFailed;
import com.homa.provider.usecase.exception.NotTheOwner;
import com.homa.provider.usecase.exception.ProviderAlreadyExists;
import com.homa.provider.usecase.exception.ProviderNotFound;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProviderAccountUseCasesTest {

    private final ProviderWorld world = new ProviderWorld();
    private final VerifyOwner ownerVerifier = new VerifyOwner(world.providerRepository, world.identityService, world.clock);

    @Test
    @Tag("PRV-1")
    void passedIdentityCheckOpensProviderWithOwner() {
        world.passedChecks.put("check-azman", ProviderWorld.azmanIdentity());

        String providerId = ownerVerifier.verify(new OwnerVerificationRequest("google|azman", "check-azman")).providerId();

        Provider provider = world.providers.get(providerId);
        assertThat(provider.subject()).isEqualTo("google|azman");
        assertThat(provider.owner().name()).isEqualTo("Azman");
        assertThat(provider.hasVerifiedPayoutAccount()).isFalse();
    }

    @Test
    @Tag("PRV-1")
    void failedIdentityCheckOpensNoProvider() {
        assertThatThrownBy(() -> ownerVerifier.verify(new OwnerVerificationRequest("google|azman", "check-unknown")))
                .isInstanceOf(IdentityCheckFailed.class);

        assertThat(world.providers).isEmpty();
    }

    @Test
    @Tag("PRV-1")
    void anOwnerUnderEighteenOpensNoProvider() {
        world.passedChecks.put("check-teen", ProviderWorld.identity("Teen", "1", TODAY.minusYears(17), Residency.CITIZEN));

        assertThatThrownBy(() -> ownerVerifier.verify(new OwnerVerificationRequest("google|teen", "check-teen")))
                .isInstanceOf(RuleViolation.class);

        assertThat(world.providers).isEmpty();
    }

    @Test
    @Tag("PRV-2")
    void oneGoogleOrAppleAccountHoldsOneProvider() {
        world.passedChecks.put("check-azman", ProviderWorld.azmanIdentity());
        ownerVerifier.verify(new OwnerVerificationRequest("google|azman", "check-azman"));

        assertThatThrownBy(() -> ownerVerifier.verify(new OwnerVerificationRequest("google|azman", "check-azman")))
                .isInstanceOf(ProviderAlreadyExists.class);

        assertThat(world.providers).hasSize(1);
    }

    @Test
    @Tag("PRV-4")
    void keepsNoCopyOfIdentityDocumentOrFaceScan() {
        world.passedChecks.put("check-azman", ProviderWorld.azmanIdentity());

        String providerId = ownerVerifier.verify(new OwnerVerificationRequest("google|azman", "check-azman")).providerId();

        Person owner = world.providers.get(providerId).owner();
        assertThat(owner.name()).isEqualTo("Azman");
        assertThat(owner.identityNumber()).isEqualTo("850312-14-5551");
        assertThat(owner.verifiedOn()).isEqualTo(TODAY.minusDays(2));
        assertThat(owner.photoId()).isEqualTo("face-azman");
        assertThat(owner.pendingPhotoId()).isNull();
        assertThat(owner.privacyConsent()).isFalse();
    }

    @Test
    @Tag("PRV-2")
    void sameSubjectHoldsOneProviderAlongsideItsCustomerAccount() {
        // Azman signs in with the same Google account he uses to reserve cleaning, and switches to Kemas Home.
        world.kemasHome();
        SignInProvider signIn = new SignInProvider(world.providerRepository);

        var found = signIn.signIn(new ProviderSignInRequest("google|azman"));
        var none = signIn.signIn(new ProviderSignInRequest("google|mei"));

        assertThat(found.hasProvider()).isTrue();
        assertThat(found.providerId()).isEqualTo("kemas-home");
        assertThat(none.hasProvider()).isFalse();
        assertThat(none.providerId()).isNull();
    }

    @Test
    @Tag("PRV-7")
    void onlyTheOwnerCanActForTheProvider() {
        world.kemasHome();
        AuthorizeProviderAction actions = new AuthorizeProviderAction(world.providerRepository);

        assertThat(actions.authorize(new ProviderActionRequest("google|azman", "kemas-home")).providerId()).isEqualTo("kemas-home");
        assertThatThrownBy(() -> actions.authorize(new ProviderActionRequest("google|siti", "kemas-home"))).isInstanceOf(NotTheOwner.class);
        assertThatThrownBy(() -> actions.authorize(new ProviderActionRequest("google|azman", "unknown"))).isInstanceOf(ProviderNotFound.class);
    }

    private SetPayoutAccount payoutAccountSetter() {
        return new SetPayoutAccount(
                world.providerRepository, world.payoutAccountVerifier, world.notifier, world.publisher, world.terms, world.clock);
    }

    @Test
    @Tag("PRV-5")
    void checksAccountNameAgainstOwnersIdentityNumber() {
        world.providers.put("kemas-home", Provider.open("kemas-home", "google|azman", Person.owner("p-azman", ProviderWorld.azmanIdentity(), TODAY)));

        PayoutAccountResponse matched = payoutAccountSetter().set(new PayoutAccountRequest("kemas-home", "bank-1"));

        assertThat(world.payoutChecks).containsExactly("bank-1 for 850312-14-5551");
        assertThat(matched.verified()).isTrue();
        assertThat(world.providers.get("kemas-home").hasVerifiedPayoutAccount()).isTrue();
    }

    @Test
    @Tag("PRV-5")
    void anAccountInAnotherNameStaysPending() {
        world.providers.put("kemas-home", Provider.open("kemas-home", "google|azman", Person.owner("p-azman", ProviderWorld.azmanIdentity(), TODAY)));
        world.payoutHolderMatches = false;

        PayoutAccountResponse response = payoutAccountSetter().set(new PayoutAccountRequest("kemas-home", "bank-9"));

        assertThat(response.verified()).isFalse();
        assertThat(world.providers.get("kemas-home").payoutAccount().reference()).isEqualTo("bank-9");
        assertThat(world.providers.get("kemas-home").hasVerifiedPayoutAccount()).isFalse();
    }

    @Test
    @Tag("PRV-9")
    void everyChangeNotifiesProviderAndPublishesPayoutAccountChanged() {
        world.kemasHome();

        payoutAccountSetter().set(new PayoutAccountRequest("kemas-home", "bank-2"));

        assertThat(world.notifications).containsExactly("payout account changed: kemas-home");
        PayoutAccountChangedIE event = world.onlyPublished(PayoutAccountChangedIE.class);
        assertThat(event.providerId()).isEqualTo("kemas-home");
        assertThat(event.accountReference()).isEqualTo("bank-2");
        assertThat(event.verified()).isTrue();
        assertThat(event.occurredAt()).isEqualTo(ProviderWorld.NOW);
        assertThat(event.eventId()).isNotNull();
    }

    @Test
    @Tag("PRV-9")
    void aChangedAccountThatIsNotYetVerifiedMakesTheProviderNotReservableUntilItIs() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.withOffering(1);
        world.payoutHolderMatches = false;

        payoutAccountSetter().set(new PayoutAccountRequest("kemas-home", "bank-2"));

        assertThat(world.onlyPublished(PayoutAccountChangedIE.class).verified()).isFalse();
        assertThat(world.onlyPublished(ProviderTermsChangedIE.class).reservable()).isFalse();
    }

    @Test
    @Tag("PRV-3")
    void newFacePhotoReplacesOldOnlyOnceVerified() {
        world.kemasHome();
        world.withSitiAndNurul();
        ReplaceFacePhoto replacer = new ReplaceFacePhoto(world.providerRepository, world.teamRepository, world.identityService);

        // Siti's new photo isn't confirmed: the old one stays and the new one waits.
        var unconfirmed = replacer.replace(new FacePhotoRequest("kemas-home", "p-siti", "photo-new"));
        Person waiting = world.teams.get("kemas-home").members().get(0).person();
        assertThat(unconfirmed.verified()).isFalse();
        assertThat(waiting.photoId()).isEqualTo("face-siti");
        assertThat(waiting.pendingPhotoId()).isEqualTo("photo-new");

        world.matchingFacePhotos.add("photo-new");
        var confirmed = replacer.replace(new FacePhotoRequest("kemas-home", "p-siti", "photo-new"));
        Person replaced = world.teams.get("kemas-home").members().get(0).person();
        assertThat(confirmed.verified()).isTrue();
        assertThat(replaced.photoId()).isEqualTo("photo-new");
        assertThat(replaced.pendingPhotoId()).isNull();
        assertThat(world.identityNumbersChecked).containsOnly("970101-14-1234");
    }

    @Test
    @Tag("PRV-3")
    void aHelpersNewPhotoLeavesTheOtherHelpersAlone() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.matchingFacePhotos.add("photo-nurul-new");

        new ReplaceFacePhoto(world.providerRepository, world.teamRepository, world.identityService)
                .replace(new FacePhotoRequest("kemas-home", "p-nurul", "photo-nurul-new"));

        assertThat(world.teams.get("kemas-home").members()).extracting(m -> m.person().photoId()).containsExactly("face-siti", "photo-nurul-new");
    }

    @Test
    @Tag("PRV-3")
    void theOwnersNewFacePhotoIsVerifiedTheSameWay() {
        world.kemasHome();
        world.withSitiAndNurul();
        world.matchingFacePhotos.add("photo-azman-new");

        var response = new ReplaceFacePhoto(world.providerRepository, world.teamRepository, world.identityService)
                .replace(new FacePhotoRequest("kemas-home", "p-azman", "photo-azman-new"));

        assertThat(response.verified()).isTrue();
        assertThat(world.providers.get("kemas-home").owner().photoId()).isEqualTo("photo-azman-new");
        assertThat(world.teams.get("kemas-home").members()).extracting(m -> m.person().photoId()).containsExactly("face-siti", "face-nurul");
    }

    @Test
    @Tag("PRV-3")
    void aPersonWhoIsNotInTheProviderHasNoPhotoToReplace() {
        world.kemasHome();

        assertThatThrownBy(() -> new ReplaceFacePhoto(world.providerRepository, world.teamRepository, world.identityService)
                        .replace(new FacePhotoRequest("kemas-home", "p-nobody", "photo")))
                .isInstanceOf(ProviderNotFound.class);
    }
}
