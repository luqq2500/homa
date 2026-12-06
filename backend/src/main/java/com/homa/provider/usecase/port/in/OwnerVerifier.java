package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.OwnerVerificationRequest;
import com.homa.provider.usecase.dto.OwnerVerificationResponse;

/** The owner verifies with their MyKad or MyPR and opens a provider (PRV-1, PRV-2, PRV-4). */
public interface OwnerVerifier {

    OwnerVerificationResponse verify(OwnerVerificationRequest request);
}
