package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.provider.usecase.dto.RequestProfilePhotoUploadResponse;
import com.homa.provider.usecase.exception.PersonNotFound;
import com.homa.provider.usecase.port.in.ProfilePhotoUploader;
import com.homa.provider.usecase.port.out.MediaStore;

/**
 * The provider is given a place to upload a new face photo for themself or a person on their team, because a photo goes
 * straight to storage and never through the app (SETUP-4).
 */
public final class PersonRequestProfilePhotoUpload implements ProfilePhotoUploader {

    private final SignedInProviders signedIn;
    private final MediaStore media;

    public PersonRequestProfilePhotoUpload(SignedInProviders signedIn, MediaStore media) {
        this.signedIn = signedIn;
        this.media = media;
    }

    @Override
    public RequestProfilePhotoUploadResponse requestUpload(RequestProfilePhotoUploadRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        PersonId personId = new PersonId(request.personId());
        if (!provider.includes(personId)) {
            throw new PersonNotFound("That person is not on this provider's team");
        }
        MediaStore.Slot slot = media.slot(personId.value(), request.contentType(), request.sizeBytes());
        return new RequestProfilePhotoUploadResponse(slot.key(), slot.url(), slot.contentType(), slot.expiresAt());
    }
}
