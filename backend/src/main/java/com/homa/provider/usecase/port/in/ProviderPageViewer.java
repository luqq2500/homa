package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ProviderPageRequest;
import com.homa.provider.usecase.dto.ProviderPageResponse;

/** A provider's page: its jobs, tools, hourly rate, travel fee, acceptance policy and gallery (OFR-2). No identity number is ever in it (PRV-6). */
public interface ProviderPageViewer {

    ProviderPageResponse view(ProviderPageRequest request);
}
