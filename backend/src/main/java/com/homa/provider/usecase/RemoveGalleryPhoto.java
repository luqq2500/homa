package com.homa.provider.usecase;

import com.homa.provider.domain.Gallery;
import com.homa.provider.usecase.dto.GalleryPhotoRemovalRequest;
import com.homa.provider.usecase.dto.GalleryPhotoRemovalResponse;
import com.homa.provider.usecase.port.in.GalleryPhotoRemover;
import com.homa.provider.usecase.port.out.GalleryRepository;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.provider.usecase.port.out.ProviderRepository;

public final class RemoveGalleryPhoto implements GalleryPhotoRemover {

    private final ProviderRepository providers;
    private final GalleryRepository galleries;
    private final MediaStore media;

    public RemoveGalleryPhoto(ProviderRepository providers, GalleryRepository galleries, MediaStore media) {
        this.providers = providers;
        this.galleries = galleries;
        this.media = media;
    }

    @Override
    public GalleryPhotoRemovalResponse remove(GalleryPhotoRemovalRequest request) {
        Providers.load(providers, request.providerId());
        Gallery gallery = galleries.of(request.providerId()).remove(request.photoId());
        galleries.save(request.providerId(), gallery);
        media.delete(request.photoId());
        return new GalleryPhotoRemovalResponse(gallery.photos().size());
    }
}
