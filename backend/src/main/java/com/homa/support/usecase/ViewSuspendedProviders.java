package com.homa.support.usecase;

import com.homa.support.usecase.dto.SuspendedProvidersRequest;
import com.homa.support.usecase.dto.SuspendedProvidersResponse;
import com.homa.support.usecase.port.in.SuspendedProvidersViewer;
import com.homa.support.usecase.port.out.SuspensionRepository;

public final class ViewSuspendedProviders implements SuspendedProvidersViewer {

    private final SuspensionRepository suspensions;

    public ViewSuspendedProviders(SuspensionRepository suspensions) {
        this.suspensions = suspensions;
    }

    @Override
    public SuspendedProvidersResponse view(SuspendedProvidersRequest request) {
        return new SuspendedProvidersResponse(suspensions.active().stream()
                .map(s -> new SuspendedProvidersResponse.Suspension(s.id(), s.providerId(), s.reportId(), s.suspendedAt()))
                .toList());
    }
}
