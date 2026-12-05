package com.homa.provider.infra.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.homa.provider.domain.Presets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class JdbcPresetCatalogTest {

    @Test
    @Tag("OFFER-1")
    void homasPresetsIncludeTheJobsAndCitiesOfTheExampleSetup() {
        Presets presets = new ProviderDatabase().presetCatalog().presets();

        assertThat(presets.jobs())
                .contains("kitchen cleaning", "laundry folding", "bathroom cleaning", "deep cleaning");
        assertThat(presets.cities()).contains("Salak Tinggi", "Cyberjaya", "Putrajaya", "Shah Alam");
        assertThat(presets.tools()).isNotEmpty();
    }
}
