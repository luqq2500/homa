package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadRequest;
import com.homa.reservation.usecase.dto.RequestAfterPhotoUploadResponse;

/** A provider asks where to upload the after-photo of a job. */
public interface AfterPhotoUploader {

    RequestAfterPhotoUploadResponse requestUpload(RequestAfterPhotoUploadRequest request);
}
