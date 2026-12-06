package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.SupportPhotoRemovalRequest;
import com.homa.provider.usecase.dto.SupportPhotoRemovalResponse;

/** Support removes a photo from any provider's gallery (SUP-8, GAL-4). Only a Support user can reach it (SUP-1). */
public interface SupportPhotoRemover {

    SupportPhotoRemovalResponse remove(SupportPhotoRemovalRequest request);
}
