package com.homa.provider.domain;

import com.homa.provider.domain.exception.RuleViolation;
import java.time.LocalDate;
import java.time.Period;

/**
 * An owner or a helper. Homa stores only their name, profile photo, verification result and MyKad or MyPR number
 * (PRV-4), and the identity number never leaves the context (PRV-5, PRV-6). A new face photo replaces the old one only
 * once it is verified (PRV-3).
 */
public record Person(
        String id,
        String name,
        String identityNumber,
        LocalDate verifiedOn,
        String photoId,
        String pendingPhotoId,
        boolean privacyConsent) {

    /** Homa-set value "Minimum age". */
    public static final int MINIMUM_AGE = 18;

    /** An owner: a Malaysian citizen or permanent resident, aged 18 or above (PRV-1). */
    public static Person owner(String id, VerifiedIdentity identity, LocalDate today) {
        return verified("PRV-1", id, identity, false, today);
    }

    /** A helper: verified with MyKad or MyPR, aged 18 or above, and agreeing to the privacy notice themselves (PRV-11). */
    public static Person helper(String id, VerifiedIdentity identity, boolean privacyConsent, LocalDate today) {
        if (!privacyConsent) {
            throw new RuleViolation("PRV-11", "A helper agrees to Homa's privacy notice themselves");
        }
        return verified("PRV-11", id, identity, true, today);
    }

    private static Person verified(String rule, String id, VerifiedIdentity identity, boolean consent, LocalDate today) {
        if (identity.residency() == Residency.FOREIGNER) {
            throw new RuleViolation(rule, "Only a Malaysian citizen or permanent resident can be verified");
        }
        if (Period.between(identity.dateOfBirth(), today).getYears() < MINIMUM_AGE) {
            throw new RuleViolation(rule, "A person must be aged " + MINIMUM_AGE + " or above");
        }
        return new Person(id, identity.name(), identity.identityNumber(), identity.verifiedOn(), identity.facePhotoId(), null, consent);
    }

    /** The new photo waits to be verified; the current one stays until then. */
    public Person withPendingPhoto(String newPhotoId) {
        return new Person(id, name, identityNumber, verifiedOn, photoId, newPhotoId, privacyConsent);
    }

    /** The verification service confirmed the pending photo. A confirmation of any other photo changes nothing. */
    public Person photoVerified(String verifiedPhotoId) {
        if (!verifiedPhotoId.equals(pendingPhotoId)) {
            return this;
        }
        return new Person(id, name, identityNumber, verifiedOn, verifiedPhotoId, null, privacyConsent);
    }
}
