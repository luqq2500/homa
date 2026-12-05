package com.homa.chat.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.chat.domain.CustomerId;
import com.homa.chat.domain.ProviderId;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** What Chat learns about customers and providers, so it can tell who is speaking. */
class HandlePartyEventsTest {

    private static final Instant EARLIER = Instant.parse("2026-12-01T00:00:00Z");

    private final ChatWorld world = new ChatWorld();

    @Test
    @Tag("CHAT-1")
    void aCustomerIsKnownByTheAccountTheySignInWith() {
        world.customerRegisters("siti-1", ChatWorld.SITI);

        assertThat(world.customers.findByAccount(ChatWorld.SITI)).contains(new CustomerId("siti-1"));
        assertThat(world.customers.findByAccount("GOOGLE:google-unknown")).isEmpty();
    }

    @Test
    @Tag("CHAT-1")
    void aProviderIsKnownByTheAccountItSignsInWithAndWhetherItCanBeReserved() {
        ProviderDirectoryEntry kemasHome = new ProviderDirectoryEntry(world);

        assertThat(kemasHome.account()).isEqualTo(ChatWorld.AZMAN);
        assertThat(kemasHome.reservable()).isTrue();
    }

    @Test
    @Tag("CHAT-1")
    void whatWasAnnouncedLastIsWhatChatKeeps() {
        world.clockMovesTo(Instant.parse("2026-12-08T12:00:00Z"));
        world.theProviderAnnounces(false, world.clock.instant());

        assertThat(new ProviderDirectoryEntry(world).reservable()).isFalse();
    }

    @Test
    @Tag("CHAT-1")
    void aLateDeliveryOfOlderNewsDoesNotBringOldTermsBack() {
        world.clockMovesTo(Instant.parse("2026-12-08T12:00:00Z"));
        world.theProviderAnnounces(false, world.clock.instant());

        world.theProviderAnnounces(true, EARLIER);

        assertThat(new ProviderDirectoryEntry(world).reservable()).isFalse();
    }

    @Test
    @Tag("CHAT-1")
    void theSameNewsToldAgainChangesNothing() {
        Instant at = world.clock.instant();

        world.theProviderAnnounces(true, at);

        assertThat(new ProviderDirectoryEntry(world).reservable()).isTrue();
        assertThat(world.providers.find(new ProviderId(ChatWorld.KEMAS_HOME)).orElseThrow().asOf()).isEqualTo(at);
    }

    /** What Chat knows of Kemas Home. */
    private record ProviderDirectoryEntry(ChatWorld world) {
        String account() {
            return world.providers.find(new ProviderId(ChatWorld.KEMAS_HOME)).orElseThrow().account();
        }

        boolean reservable() {
            return world.providers.find(new ProviderId(ChatWorld.KEMAS_HOME)).orElseThrow().reservable();
        }
    }
}
