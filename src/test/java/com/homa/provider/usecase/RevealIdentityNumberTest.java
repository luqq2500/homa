package com.homa.provider.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.homa.provider.domain.IdentityNumberView;
import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import com.homa.provider.domain.SupportAgent;
import com.homa.provider.usecase.dto.FindProvidersRequest;
import com.homa.provider.usecase.dto.RevealIdentityNumberRequest;
import com.homa.provider.usecase.dto.RevealIdentityNumberResponse;
import com.homa.provider.usecase.dto.ViewProviderPageRequest;
import com.homa.provider.usecase.exception.PersonNotFound;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RevealIdentityNumberTest {

    private final ProviderWorld world = new ProviderWorld();

    @Test
    @Tag("SETUP-6")
    void aSupportAgentWhoOpensTheHelpersNumberForACaseIsRecorded() {
        world.azmanOpensKemasHome();
        String siti = world.azmanAddsSiti();

        RevealIdentityNumberResponse response =
                world.identityNumberRevealer.reveal(new RevealIdentityNumberRequest("agent-7", siti));

        assertThat(response.identityNumber()).isEqualTo("950310105678");
        assertThat(world.persons.findById(new PersonId(siti)).orElseThrow().numberViews())
                .containsExactly(new IdentityNumberView(new SupportAgent("agent-7"), world.clock.instant()));
    }

    @Test
    @Tag("SETUP-6")
    void everyViewIsRecordedNotJustTheFirst() {
        world.azmanOpensKemasHome();
        String siti = world.azmanAddsSiti();
        world.identityNumberRevealer.reveal(new RevealIdentityNumberRequest("agent-7", siti));
        world.clock.advance(Duration.ofHours(1));

        world.identityNumberRevealer.reveal(new RevealIdentityNumberRequest("agent-9", siti));

        assertThat(world.persons.findById(new PersonId(siti)).orElseThrow().numberViews())
                .extracting(IdentityNumberView::agent)
                .containsExactly(new SupportAgent("agent-7"), new SupportAgent("agent-9"));
    }

    @Test
    @Tag("SETUP-6")
    void aPersonHomaDoesNotKnowHasNoNumberToOpen() {
        assertThatThrownBy(() -> world.identityNumberRevealer.reveal(
                        new RevealIdentityNumberRequest("agent-7", "nobody")))
                .isInstanceOf(PersonNotFound.class)
                .hasMessage("That person is not known");
    }

    @Test
    @Tag("SETUP-6")
    void noProviderOrCustomerEverSeesAnIdentityNumber() {
        world.kemasHomeGoesLive();
        String everythingAProviderSees = world.providerPageViewer
                        .view(new ViewProviderPageRequest(
                                world.providers.findBySignInSubject(
                                                new SignInSubject(
                                                        SignInProvider.GOOGLE,
                                                        ProviderWorld.AZMAN))
                                        .orElseThrow()
                                        .id()
                                        .value()))
                        .toString()
                + world.providerFinder.find(new FindProvidersRequest("Cyberjaya"));

        assertThat(everythingAProviderSees).doesNotContain("800101141234").doesNotContain("950310105678");
    }
}
