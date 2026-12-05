package com.homa.chat.usecase.port.out;

import com.homa.chat.domain.ProviderId;
import java.time.Instant;
import java.util.Optional;

/** The providers Provider has announced, with the account each signs in with and whether it can be reserved. */
public interface ProviderDirectory {

    /** What was last announced about a provider, and when. */
    record Entry(ProviderId id, String account, boolean reservable, Instant asOf) {}

    Optional<Entry> find(ProviderId id);

    Optional<Entry> findByAccount(String account);

    void save(Entry entry);
}
