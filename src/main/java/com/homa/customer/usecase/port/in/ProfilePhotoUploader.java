package com.homa.customer.usecase.port.in;

import com.homa.customer.usecase.dto.RequestProfilePhotoUploadRequest;
import com.homa.customer.usecase.dto.RequestProfilePhotoUploadResponse;

/** A person who signed in asks where to upload a profile photo, before or after registering. */
public interface ProfilePhotoUploader {

    RequestProfilePhotoUploadResponse requestUpload(RequestProfilePhotoUploadRequest request);
}
