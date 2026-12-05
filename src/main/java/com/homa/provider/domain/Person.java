package com.homa.provider.domain;

import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A provider or a helper: someone Homa has verified. A person exists only once their check passed, so having one is
 * the proof that they are a Malaysian citizen or permanent resident, aged 18 or above, who agreed to the privacy
 * notice themselves (SETUP-1, TEAM-1).
 */
public final class Person {

    public static final int MINIMUM_AGE = 18;

    private final PersonId id;
    private String name;
    private final IdentityNumber identityNumber;
    private Instant verifiedAt;
    private Instant privacyNoticeAgreedAt;
    private PhotoRef photo;
    private PhotoRef pendingPhoto;
    private final List<IdentityNumberView> numberViews;

    private Person(
            PersonId id,
            String name,
            IdentityNumber identityNumber,
            Instant verifiedAt,
            Instant privacyNoticeAgreedAt,
            PhotoRef photo,
            PhotoRef pendingPhoto,
            List<IdentityNumberView> numberViews) {
        this.id = Objects.requireNonNull(id, "id");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("The name is required");
        }
        this.name = name;
        this.identityNumber = Objects.requireNonNull(identityNumber, "identityNumber");
        this.verifiedAt = Objects.requireNonNull(verifiedAt, "verifiedAt");
        this.privacyNoticeAgreedAt = Objects.requireNonNull(privacyNoticeAgreedAt, "privacyNoticeAgreedAt");
        this.photo = Objects.requireNonNull(photo, "photo");
        this.pendingPhoto = pendingPhoto;
        this.numberViews = new ArrayList<>(numberViews);
    }

    /** Homa's decision on what a check means. {@code today} is the date in Malaysia. */
    public static Person verify(PersonId id, IdentityCheck check, LocalDate today) {
        if (!check.passed()) {
            throw new ProviderRuleViolation("The identity check did not pass");
        }
        if (check.residency() == Residency.FOREIGNER) {
            throw new ProviderRuleViolation(
                    "Only a Malaysian citizen or permanent resident can be verified with a MyKad or MyPR");
        }
        if (Period.between(check.dateOfBirth(), today).getYears() < MINIMUM_AGE) {
            throw new ProviderRuleViolation("A person must be aged " + MINIMUM_AGE + " or above");
        }
        if (!check.agreedToPrivacyNotice()) {
            throw new ProviderRuleViolation("A person must agree to Homa's privacy notice themselves");
        }
        return new Person(
                id,
                check.name(),
                check.number(),
                check.checkedAt(),
                check.checkedAt(),
                check.facePhoto(),
                null,
                List.of());
    }

    /**
     * A person Homa already knows is verified again, for example a removed helper who is added back. The number
     * recognises them: it must be the same one. The new check replaces what Homa holds about them.
     */
    public void verifyAgain(IdentityCheck check, LocalDate today) {
        Person fresh = verify(id, check, today);
        if (!fresh.identityNumber.equals(identityNumber)) {
            throw new ProviderRuleViolation("The check is for a different MyKad or MyPR number");
        }
        this.name = fresh.name;
        this.verifiedAt = fresh.verifiedAt;
        this.privacyNoticeAgreedAt = fresh.privacyNoticeAgreedAt;
        this.photo = fresh.photo;
        this.pendingPhoto = null;
    }

    /** Rebuilds a stored person. */
    public static Person restore(
            PersonId id,
            String name,
            IdentityNumber identityNumber,
            Instant verifiedAt,
            Instant privacyNoticeAgreedAt,
            PhotoRef photo,
            PhotoRef pendingPhoto,
            List<IdentityNumberView> numberViews) {
        return new Person(id, name, identityNumber, verifiedAt, privacyNoticeAgreedAt, photo, pendingPhoto, numberViews);
    }

    /** A new photo waits here. The photo in use stays until this one is verified (SETUP-4). */
    public void proposePhoto(PhotoRef newPhoto) {
        this.pendingPhoto = Objects.requireNonNull(newPhoto, "newPhoto");
    }

    public void approvePendingPhoto() {
        this.photo = pendingPhotoOrFail();
        this.pendingPhoto = null;
    }

    public void rejectPendingPhoto() {
        pendingPhotoOrFail();
        this.pendingPhoto = null;
    }

    private PhotoRef pendingPhotoOrFail() {
        if (pendingPhoto == null) {
            throw new ProviderRuleViolation("There is no new photo waiting to be verified");
        }
        return pendingPhoto;
    }

    /** The only way to read the number for a person: Support, and the view is recorded (SETUP-6). */
    public IdentityNumber revealNumberTo(SupportAgent agent, Instant at) {
        numberViews.add(new IdentityNumberView(agent, at));
        return identityNumber;
    }

    public PersonId id() {
        return id;
    }

    public String name() {
        return name;
    }

    /**
     * For storing the person and for checking a payout account's holder (SETUP-6). It never goes to a customer or a
     * provider.
     */
    public IdentityNumber identityNumber() {
        return identityNumber;
    }

    public Instant verifiedAt() {
        return verifiedAt;
    }

    public Instant privacyNoticeAgreedAt() {
        return privacyNoticeAgreedAt;
    }

    public PhotoRef photo() {
        return photo;
    }

    public Optional<PhotoRef> pendingPhoto() {
        return Optional.ofNullable(pendingPhoto);
    }

    public List<IdentityNumberView> numberViews() {
        return Collections.unmodifiableList(numberViews);
    }
}
