package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.Presets;

/** Homa's presets of jobs, tools and cities (OFFER-1). */
public interface PresetCatalog {

    Presets presets();
}
