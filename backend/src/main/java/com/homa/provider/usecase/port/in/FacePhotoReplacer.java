package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.FacePhotoRequest;
import com.homa.provider.usecase.dto.FacePhotoResponse;

/** An owner or helper gets a new face photo; it replaces the old one only once verified (PRV-3). */
public interface FacePhotoReplacer {

    FacePhotoResponse replace(FacePhotoRequest request);
}
