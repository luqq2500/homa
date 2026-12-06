package com.homa.provider.usecase;

import com.homa.provider.domain.Gallery;
import com.homa.provider.usecase.dto.GalleryPhotoReplacementRequest;
import com.homa.provider.usecase.dto.GalleryPhotoReplacementResponse;
import com.homa.provider.usecase.port.in.GalleryPhotoReplacer;
import com.homa.provider.usecase.port.out.GalleryRepository;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.util.UUID;

public final class ReplaceGalleryPhoto implements GalleryPhotoReplacer {

    private final ProviderRepository providers;
    private final GalleryRepository galleries;
    private final MediaStore media;

    public ReplaceGalleryPhoto(ProviderRepository providers, GalleryRepository galleries, MediaStore media) {
        this.providers = providers;
        this.galleries = galleries;
        this.media = media;
    }

    @Override
    public GalleryPhotoReplacementResponse replace(GalleryPhotoReplacementRequest request) {
        Providers.load(providers, request.providerId());
        String newPhotoId = UUID.randomUUID().toString();
        Gallery gallery = galleries.of(request.providerId()).replace(request.photoId(), newPhotoId);
        media.keep(request.fileReference(), newPhotoId);
        galleries.save(request.providerId(), gallery);
        media.delete(request.photoId());
        return new GalleryPhotoReplacementResponse(newPhotoId);
    }
}
