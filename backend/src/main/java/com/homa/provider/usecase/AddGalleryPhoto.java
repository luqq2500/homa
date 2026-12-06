package com.homa.provider.usecase;

import com.homa.provider.domain.Gallery;
import com.homa.provider.usecase.dto.GalleryPhotoAdditionRequest;
import com.homa.provider.usecase.dto.GalleryPhotoAdditionResponse;
import com.homa.provider.usecase.port.in.GalleryPhotoAdder;
import com.homa.provider.usecase.port.out.GalleryRepository;
import com.homa.provider.usecase.port.out.MediaStore;
import com.homa.provider.usecase.port.out.ProviderRepository;
import java.util.UUID;

public final class AddGalleryPhoto implements GalleryPhotoAdder {

    private final ProviderRepository providers;
    private final GalleryRepository galleries;
    private final MediaStore media;

    public AddGalleryPhoto(ProviderRepository providers, GalleryRepository galleries, MediaStore media) {
        this.providers = providers;
        this.galleries = galleries;
        this.media = media;
    }

    @Override
    public GalleryPhotoAdditionResponse add(GalleryPhotoAdditionRequest request) {
        Providers.load(providers, request.providerId());
        String photoId = UUID.randomUUID().toString();
        // The gallery decides first: a 16th photo is refused before anything is stored (GAL-1).
        Gallery gallery = galleries.of(request.providerId()).add(photoId);
        media.keep(request.fileReference(), photoId);
        galleries.save(request.providerId(), gallery);
        return new GalleryPhotoAdditionResponse(photoId);
    }
}
