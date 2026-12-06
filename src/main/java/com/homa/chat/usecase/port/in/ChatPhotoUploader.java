package com.homa.chat.usecase.port.in;

import com.homa.chat.usecase.dto.RequestChatPhotoUploadRequest;
import com.homa.chat.usecase.dto.RequestChatPhotoUploadResponse;

/** The customer or the provider of a chat asks where to upload the photo of a message. */
public interface ChatPhotoUploader {

    RequestChatPhotoUploadResponse requestUpload(RequestChatPhotoUploadRequest request);
}
