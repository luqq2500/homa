package com.homa.provider.domain;

import java.util.Set;

/** Homa's presets: the only jobs, tools and cities a provider can choose from (OFR-1). */
public record Presets(Set<String> jobs, Set<String> tools, Set<String> cities) {

    public Presets {
        jobs = Set.copyOf(jobs);
        tools = Set.copyOf(tools);
        cities = Set.copyOf(cities);
    }
}
