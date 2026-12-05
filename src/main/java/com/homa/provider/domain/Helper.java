package com.homa.provider.domain;

import java.util.Objects;

/** A person on a provider's team. Only an active helper can be sent to jobs (TEAM-3). */
public record Helper(PersonId personId, HelperStatus status) {

    public Helper {
        Objects.requireNonNull(personId, "personId");
        Objects.requireNonNull(status, "status");
    }

    public boolean isActive() {
        return status == HelperStatus.ACTIVE;
    }
}
