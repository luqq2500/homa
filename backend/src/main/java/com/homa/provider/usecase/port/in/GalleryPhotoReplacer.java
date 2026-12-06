package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.GalleryPhotoReplacementRequest;
import com.homa.provider.usecase.dto.GalleryPhotoReplacementResponse;

/** The provider replaces a photo (GAL-3). */
public interface GalleryPhotoReplacer {

    GalleryPhotoReplacementResponse replace(GalleryPhotoReplacementRequest request);
}
