package com.homa.provider.usecase;

import com.homa.provider.domain.Gallery;
import com.homa.provider.usecase.dto.GalleryPhotoMoveRequest;
import com.homa.provider.usecase.dto.GalleryPhotoMoveResponse;
import com.homa.provider.usecase.port.in.GalleryPhotosOrderer;
import com.homa.provider.usecase.port.out.GalleryRepository;
import com.homa.provider.usecase.port.out.ProviderRepository;

public final class OrderGalleryPhotos implements GalleryPhotosOrderer {

    private final ProviderRepository providers;
    private final GalleryRepository galleries;

    public OrderGalleryPhotos(ProviderRepository providers, GalleryRepository galleries) {
        this.providers = providers;
        this.galleries = galleries;
    }

    @Override
    public GalleryPhotoMoveResponse move(GalleryPhotoMoveRequest request) {
        Providers.load(providers, request.providerId());
        Gallery gallery = galleries.of(request.providerId()).move(request.photoId(), request.place());
        galleries.save(request.providerId(), gallery);
        return new GalleryPhotoMoveResponse(gallery.photos());
    }
}
