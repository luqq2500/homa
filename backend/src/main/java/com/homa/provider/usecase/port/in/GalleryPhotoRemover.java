package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.GalleryPhotoRemovalRequest;
import com.homa.provider.usecase.dto.GalleryPhotoRemovalResponse;

/** The provider removes a photo (GAL-3). */
public interface GalleryPhotoRemover {

    GalleryPhotoRemovalResponse remove(GalleryPhotoRemovalRequest request);
}
