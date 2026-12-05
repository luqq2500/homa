package com.homa.provider.domain;

import java.util.Objects;
import java.util.Set;

/** The jobs, tools and cities Homa offers for a provider to choose from (OFFER-1). */
public record Presets(Set<String> jobs, Set<String> tools, Set<String> cities) {

    public Presets {
        Objects.requireNonNull(jobs, "jobs");
        Objects.requireNonNull(tools, "tools");
        Objects.requireNonNull(cities, "cities");
        jobs = Set.copyOf(jobs);
        tools = Set.copyOf(tools);
        cities = Set.copyOf(cities);
    }
}
