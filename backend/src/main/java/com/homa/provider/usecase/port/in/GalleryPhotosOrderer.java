package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.GalleryPhotoMoveRequest;
import com.homa.provider.usecase.dto.GalleryPhotoMoveResponse;

/** The provider sets the order of its photos (GAL-2). */
public interface GalleryPhotosOrderer {

    GalleryPhotoMoveResponse move(GalleryPhotoMoveRequest request);
}
