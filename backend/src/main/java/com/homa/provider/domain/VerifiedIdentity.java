package com.homa.provider.domain;

import java.time.LocalDate;

/**
 * The facts the identity verification service confirms about a person after a MyKad or MyPR check (PRV-1, PRV-11). It
 * holds no copy of the document and no face-scan data: those stay with the service (PRV-4).
 */
public record VerifiedIdentity(
        String name, String identityNumber, LocalDate dateOfBirth, Residency residency, String facePhotoId, LocalDate verifiedOn) {}
