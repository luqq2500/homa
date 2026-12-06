package com.homa.customer.usecase;

import com.homa.customer.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.customer.usecase.dto.RequestProfilePhotoUploadResponse;
import com.homa.customer.usecase.port.in.ProfilePhotoUploader;
import com.homa.customer.usecase.port.out.MediaStore;

/**
 * A person who signed in is given a place to upload a profile photo, because a photo goes straight to storage and never
 * through the app (RES-1). The photo is optional, and is kept for the account that uploaded it.
 */
public final class CustomerRequestProfilePhotoUpload implements ProfilePhotoUploader {

    private final MediaStore media;

    public CustomerRequestProfilePhotoUpload(MediaStore media) {
        this.media = media;
    }

    @Override
    public RequestProfilePhotoUploadResponse requestUpload(RequestProfilePhotoUploadRequest request) {
        MediaStore.Slot slot = media.slot(request.account(), request.contentType(), request.sizeBytes());
        return new RequestProfilePhotoUploadResponse(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }
}
