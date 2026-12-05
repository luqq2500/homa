package com.homa.payment.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.payment.domain.PayoutAccount;
import com.homa.payment.domain.ProviderId;
import com.homa.testsupport.PostgresTestDatabase;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

class JdbcPayoutAccountsTest {

    private static final ProviderId KEMAS_HOME = new ProviderId("kemas-home");
    private static final Instant MONDAY = Instant.parse("2026-12-07T12:00:00Z");

    private final JdbcPayoutAccounts accounts =
            new JdbcPayoutAccounts(JdbcClient.create(PostgresTestDatabase.freshMigratedSchema()));

    @Test
    @Tag("SETUP-7")
    void aProviderWithNoPayoutAccountHasNone() {
        assertThat(accounts.find(KEMAS_HOME)).isEmpty();
    }

    @Test
    @Tag("SETUP-7")
    void kemasHomesVerifiedAccountComesBackAsItWasAnnounced() {
        accounts.save(new PayoutAccount(KEMAS_HOME, "acct_maybank", true, MONDAY));

        PayoutAccount found = accounts.find(KEMAS_HOME).orElseThrow();

        assertThat(found.providerId()).isEqualTo(KEMAS_HOME);
        assertThat(found.reference()).isEqualTo("acct_maybank");
        assertThat(found.verified()).isTrue();
        assertThat(found.asOf()).isEqualTo(MONDAY);
    }

    @Test
    @Tag("SETUP-7")
    void aChangedAccountTakesThePlaceOfTheOldOne() {
        accounts.save(new PayoutAccount(KEMAS_HOME, "acct_maybank", true, MONDAY));

        accounts.save(new PayoutAccount(KEMAS_HOME, "acct_cimb", false, MONDAY.plusSeconds(60)));

        PayoutAccount found = accounts.find(KEMAS_HOME).orElseThrow();
        assertThat(found.reference()).isEqualTo("acct_cimb");
        assertThat(found.verified()).isFalse();
        assertThat(found.asOf()).isEqualTo(MONDAY.plusSeconds(60));
    }

    @Test
    @Tag("SETUP-7")
    void eachProviderHasItsOwnAccount() {
        accounts.save(new PayoutAccount(KEMAS_HOME, "acct_maybank", true, MONDAY));
        accounts.save(new PayoutAccount(new ProviderId("rina-cleaning"), "acct_rina", false, MONDAY));

        assertThat(accounts.find(KEMAS_HOME).orElseThrow().reference()).isEqualTo("acct_maybank");
        assertThat(accounts.find(new ProviderId("rina-cleaning")).orElseThrow().reference()).isEqualTo("acct_rina");
    }
}
