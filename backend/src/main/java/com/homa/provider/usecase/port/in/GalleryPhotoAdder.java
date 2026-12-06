package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.GalleryPhotoAdditionRequest;
import com.homa.provider.usecase.dto.GalleryPhotoAdditionResponse;

/** The provider adds a photo to its gallery (GAL-1, GAL-3). */
public interface GalleryPhotoAdder {

    GalleryPhotoAdditionResponse add(GalleryPhotoAdditionRequest request);
}
