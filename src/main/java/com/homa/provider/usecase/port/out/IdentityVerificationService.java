package com.homa.provider.usecase.port.out;

import com.homa.provider.domain.IdentityCheck;
import com.homa.provider.domain.IdentityNumber;
import com.homa.provider.domain.PhotoRef;

/**
 * The identity verification service. It confirms facts and keeps the document copies and face-scan data to itself
 * (SETUP-5). Homa decides what the facts mean.
 */
public interface IdentityVerificationService {

    /** The facts of a finished verification: the person scanned their MyKad or MyPR, took a face photo and agreed. */
    IdentityCheck check(String verificationId);

    /** Whether the face in the photo is the face of the person who holds the number. */
    boolean faceMatches(IdentityNumber number, PhotoRef photo);
}
