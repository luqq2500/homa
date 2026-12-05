package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ReplaceProfilePhotoRequest;
import com.homa.provider.usecase.dto.ReplaceProfilePhotoResponse;

public interface ProfilePhotoReplacer {

    ReplaceProfilePhotoResponse replace(ReplaceProfilePhotoRequest request);
}
