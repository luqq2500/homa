package com.homa.provider.usecase;

import com.homa.provider.domain.Offering;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ProviderPageRequest;
import com.homa.provider.usecase.dto.ProviderPageResponse;
import com.homa.provider.usecase.exception.ProviderNotFound;
import com.homa.provider.usecase.port.in.ProviderPageViewer;
import com.homa.provider.usecase.port.out.GalleryRepository;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.provider.usecase.port.out.OfferingRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;
import com.homa.provider.usecase.port.out.TeamRepository;

/** The same page serves customers and the owner's preview of it (F3). It never carries an identity number (PRV-6). */
public final class ViewProviderPage implements ProviderPageViewer {

    private final ProviderRepository providers;
    private final TeamRepository teams;
    private final OfferingRepository offerings;
    private final GalleryRepository galleries;
    private final MediaStore media;

    public ViewProviderPage(
            ProviderRepository providers, TeamRepository teams, OfferingRepository offerings, GalleryRepository galleries, MediaStore media) {
        this.providers = providers;
        this.teams = teams;
        this.offerings = offerings;
        this.galleries = galleries;
        this.media = media;
    }

    @Override
    public ProviderPageResponse view(ProviderPageRequest request) {
        Provider provider = Providers.load(providers, request.providerId());
        Offering offering = offerings.of(provider.id()).orElseThrow(() -> new ProviderNotFound("Provider " + provider.id() + " has no page yet"));
        return new ProviderPageResponse(
                provider.id(),
                provider.isReservable(teams.of(provider.id())),
                offering.jobs(),
                offering.tools(),
                offering.cities(),
                offering.hourlyRate(),
                offering.travelFee(),
                offering.policy().name(),
                offering.minimumNotice().toMinutes(),
                offering.minimumHelpers(),
                offering.minimumDuration().toMinutes(),
                galleries.of(provider.id()).photos().stream()
                        .map(photoId -> new ProviderPageResponse.GalleryPhoto(photoId, media.urlOf(photoId)))
                        .toList());
    }
}
