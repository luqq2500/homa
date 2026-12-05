package com.homa.provider.domain;

import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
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

    /** What a purged person's name and photo say instead (Compliance: retention). */
    public static final String REMOVED = "Removed";

    private static final Period RETENTION = Period.ofMonths(12);
    private static final ZoneId MALAYSIA = ZoneId.of("Asia/Kuala_Lumpur");

    private final PersonId id;
    private String name;
    private IdentityNumber identityNumber;
    private Instant verifiedAt;
    private Instant privacyNoticeAgreedAt;
    private PhotoRef photo;
    private PhotoRef pendingPhoto;
    private final List<IdentityNumberView> numberViews;
    private Instant leftAt;
    private Instant purgedAt;

    private Person(
            PersonId id,
            String name,
            IdentityNumber identityNumber,
            Instant verifiedAt,
            Instant privacyNoticeAgreedAt,
            PhotoRef photo,
            PhotoRef pendingPhoto,
            List<IdentityNumberView> numberViews,
            Instant leftAt,
            Instant purgedAt) {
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
        this.leftAt = leftAt;
        this.purgedAt = purgedAt;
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
                List.of(),
                null,
                null);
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
        this.leftAt = null;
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
            List<IdentityNumberView> numberViews,
            Instant leftAt,
            Instant purgedAt) {
        return new Person(
                id, name, identityNumber, verifiedAt, privacyNoticeAgreedAt, photo, pendingPhoto, numberViews, leftAt, purgedAt);
    }

    /**
     * The person is on no team any more: they were removed, or the provider they were part of closed. Homa keeps their
     * identity data for twelve months from now (Compliance: retention). Being verified again, to join a team, starts the
     * time over.
     */
    public void leaves(Instant now) {
        if (leftAt == null) {
            leftAt = Objects.requireNonNull(now, "now");
        }
    }

    /**
     * Twelve months after the person left, their name, number and photos are removed. Support's record of who opened the
     * number stays. True when something was removed now (Compliance: retention).
     */
    public boolean purge(Instant now) {
        if (purgedAt != null || leftAt == null || now.isBefore(leftAt.atZone(MALAYSIA).plus(RETENTION).toInstant())) {
            return false;
        }
        name = REMOVED;
        identityNumber = IdentityNumber.REMOVED;
        photo = new PhotoRef(REMOVED);
        pendingPhoto = null;
        purgedAt = now;
        return true;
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
        if (purgedAt != null) {
            throw new ProviderRuleViolation("This person's identity data was removed");
        }
        numberViews.add(new IdentityNumberView(agent, at));
        return identityNumber;
    }

    public PersonId id() {
        return id;
    }

    /** When the person stopped being on any team, if they did. */
    public Optional<Instant> leftAt() {
        return Optional.ofNullable(leftAt);
    }

    public boolean isPurged() {
        return purgedAt != null;
    }

    public Optional<Instant> purgedAt() {
        return Optional.ofNullable(purgedAt);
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
