package com.homa.chat.usecase;

import com.homa.chat.domain.ProviderId;
import com.homa.chat.usecase.port.out.ProviderDirectory;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The providers Chat knows, kept in memory. */
final class InMemoryProviderDirectory implements ProviderDirectory {

    private final Map<ProviderId, Entry> byId = new HashMap<>();

    @Override
    public Optional<Entry> find(ProviderId id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public Optional<Entry> findByAccount(String account) {
        return byId.values().stream().filter(entry -> entry.account().equals(account)).findFirst();
    }

    @Override
    public void save(Entry entry) {
        byId.put(entry.id(), entry);
    }
}
