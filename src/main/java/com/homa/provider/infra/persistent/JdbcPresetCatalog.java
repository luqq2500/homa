package com.homa.provider.infra.persistent;

import com.homa.provider.domain.Presets;
import com.homa.provider.usecase.port.out.PresetCatalog;
import java.util.HashSet;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Homa's presets of jobs, tools and cities, from the preset table. */
public final class JdbcPresetCatalog implements PresetCatalog {

    private final JdbcClient jdbc;

    public JdbcPresetCatalog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Presets presets() {
        Set<String> jobs = new HashSet<>();
        Set<String> tools = new HashSet<>();
        Set<String> cities = new HashSet<>();
        jdbc.sql("SELECT kind, name FROM preset").query((rs, row) -> {
            String kind = rs.getString("kind");
            String name = rs.getString("name");
            switch (kind) {
                case "job" -> jobs.add(name);
                case "tool" -> tools.add(name);
                default -> cities.add(name);
            }
            return name;
        }).list();
        return new Presets(jobs, tools, cities);
    }
}
