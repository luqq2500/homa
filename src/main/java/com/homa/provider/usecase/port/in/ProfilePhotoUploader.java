package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.provider.usecase.dto.RequestProfilePhotoUploadResponse;

/** A provider asks where to upload a new face photo of a person on their team. */
public interface ProfilePhotoUploader {

    RequestProfilePhotoUploadResponse requestUpload(RequestProfilePhotoUploadRequest request);
}
