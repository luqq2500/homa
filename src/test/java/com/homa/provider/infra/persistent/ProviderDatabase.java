package com.homa.provider.infra.persistent;

import com.homa.provider.domain.CheckBuilder;
import com.homa.provider.domain.Person;
import com.homa.provider.domain.Provider;
import com.homa.provider.domain.ProviderId;
import com.homa.provider.domain.SignInProvider;
import com.homa.provider.domain.SignInSubject;
import com.homa.testsupport.PostgresTestDatabase;
import java.util.Base64;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;

/** A fresh migrated Postgres with the Provider repositories on it. */
final class ProviderDatabase {

    static final String MASTER_KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    final DataSource dataSource = PostgresTestDatabase.freshMigratedSchema();
    final JdbcClient jdbc = JdbcClient.create(dataSource);
    final SecretBox secrets = new SecretBox(MASTER_KEY);
    final JdbcPersons persons = new JdbcPersons(jdbc, secrets);
    final JdbcProviders providers = new JdbcProviders(jdbc);
    final JdbcOfferings offerings = new JdbcOfferings(jdbc);
    final JdbcCalendars calendars = new JdbcCalendars(jdbc);

    JdbcPresetCatalog presetCatalog() {
        return new JdbcPresetCatalog(jdbc);
    }

    /** Azman, verified and saved. */
    Person savedAzman() {
        Person azman = CheckBuilder.azman().verifiedPerson();
        persons.save(azman);
        return azman;
    }

    /** Kemas Home, owned by a saved Azman, and saved. */
    Provider savedKemasHome() {
        Person azman = savedAzman();
        return savedProviderOf(azman, "Kemas Home", "google-azman");
    }

    Provider savedProviderOf(Person person, String name, String subject) {
        Provider provider = Provider.open(
                ProviderId.generate(), name, person, new SignInSubject(SignInProvider.GOOGLE, subject));
        providers.save(provider);
        return provider;
    }
}
