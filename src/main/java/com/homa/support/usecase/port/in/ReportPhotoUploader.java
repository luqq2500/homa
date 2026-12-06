package com.homa.support.usecase.port.in;

import com.homa.support.usecase.dto.RequestReportPhotoUploadRequest;
import com.homa.support.usecase.dto.RequestReportPhotoUploadResponse;

/** A party to a reservation asks where to upload the photo of a report or an answer. */
public interface ReportPhotoUploader {

    RequestReportPhotoUploadResponse requestUpload(RequestReportPhotoUploadRequest request);
}
