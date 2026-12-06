package com.homa.provider.usecase;

import com.homa.provider.domain.Gallery;
import com.homa.provider.usecase.dto.SupportPhotoRemovalRequest;
import com.homa.provider.usecase.dto.SupportPhotoRemovalResponse;
import com.homa.provider.usecase.port.in.SupportPhotoRemover;
import com.homa.provider.usecase.port.out.GalleryRepository;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.provider.usecase.port.out.ProviderRepository;

/** Reached only by a Support user (SUP-1): the Console's endpoint is closed to everyone else. */
public final class RemoveGalleryPhotoAsSupport implements SupportPhotoRemover {

    private final ProviderRepository providers;
    private final GalleryRepository galleries;
    private final MediaStore media;

    public RemoveGalleryPhotoAsSupport(ProviderRepository providers, GalleryRepository galleries, MediaStore media) {
        this.providers = providers;
        this.galleries = galleries;
        this.media = media;
    }

    @Override
    public SupportPhotoRemovalResponse remove(SupportPhotoRemovalRequest request) {
        Providers.load(providers, request.providerId());
        Gallery gallery = galleries.of(request.providerId()).remove(request.photoId());
        galleries.save(request.providerId(), gallery);
        media.delete(request.photoId());
        return new SupportPhotoRemovalResponse(gallery.photos().size());
    }
}
