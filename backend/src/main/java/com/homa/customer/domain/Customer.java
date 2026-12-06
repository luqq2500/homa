package com.homa.customer.domain;

import com.homa.customer.domain.exception.RuleViolation;

/**
 * A customer: signs in with Google or Apple (CUS-2), has a name, a phone number verified with a one-time code (CUS-3),
 * one address with its city (CUS-4) and an arrival note, and has agreed to the Terms of Service (CUS-1). They change
 * their details in My account (CUS-5) and can delete their account (CUS-7).
 */
public record Customer(
        String id,
        String subject,
        String name,
        String photo,
        String verifiedPhone,
        String pendingPhone,
        String address,
        String city,
        String arrivalNote,
        String acceptedTermsVersion,
        Status status) {

    public enum Status {
        ACTIVE,
        /** The customer asked to delete their account: their reservations are being withdrawn or cancelled first (CUS-7). */
        DELETION_REQUESTED,
        /** None of their reservations is open any more: the account can be erased. */
        READY_TO_ERASE,
        DELETED
    }

    /** Registers with a name, a phone number, an address with its city and an arrival note, agreeing to the Terms of Service. The photo is optional (CUS-1). */
    public static Customer register(
            String id, String subject, String name, String photo, String phone, String address, String city, String arrivalNote, String acceptedTermsVersion) {
        requireGiven(name, "a name");
        requireGiven(phone, "a phone number");
        requireGiven(address, "an address");
        requireGiven(city, "the address's city");
        requireGiven(arrivalNote, "an arrival note");
        requireGiven(acceptedTermsVersion, "agreement to the Terms of Service");
        return new Customer(id, subject, name, photo, null, phone, address, city, arrivalNote, acceptedTermsVersion, Status.ACTIVE);
    }

    private static void requireGiven(String value, String what) {
        if (value == null || value.isBlank()) {
            throw new RuleViolation("CUS-1", "A customer registers with " + what);
        }
    }

    /** The one-time code was right: the pending phone becomes the verified one (CUS-3). */
    public Customer phoneVerified(String phone) {
        if (pendingPhone == null || !pendingPhone.equals(phone)) {
            throw new RuleViolation("CUS-3", "There is no pending phone number " + phone + " to verify");
        }
        return new Customer(id, subject, name, photo, phone, null, address, city, arrivalNote, acceptedTermsVersion, status);
    }

    /** A changed phone number waits for its code; the old one stays until the new one is verified (CUS-3). */
    public Customer changePhone(String phone) {
        requireGiven(phone, "a phone number");
        return new Customer(id, subject, name, photo, verifiedPhone, phone, address, city, arrivalNote, acceptedTermsVersion, status);
    }

    /** A customer has exactly one address: a new one replaces the old (CUS-4). */
    public Customer changeAddress(String newAddress, String newCity) {
        requireGiven(newAddress, "an address");
        requireGiven(newCity, "the address's city");
        return new Customer(id, subject, name, photo, verifiedPhone, pendingPhone, newAddress, newCity, arrivalNote, acceptedTermsVersion, status);
    }

    public Customer changeName(String newName) {
        requireGiven(newName, "a name");
        return new Customer(id, subject, newName, photo, verifiedPhone, pendingPhone, address, city, arrivalNote, acceptedTermsVersion, status);
    }

    public Customer changeArrivalNote(String newNote) {
        requireGiven(newNote, "an arrival note");
        return new Customer(id, subject, name, photo, verifiedPhone, pendingPhone, address, city, newNote, acceptedTermsVersion, status);
    }

    public Customer changePhoto(String newPhoto) {
        return new Customer(id, subject, name, newPhoto, verifiedPhone, pendingPhone, address, city, arrivalNote, acceptedTermsVersion, status);
    }

    /** A customer can reserve once they have a verified phone number (CUS-3). */
    public boolean canReserve() {
        return status == Status.ACTIVE && verifiedPhone != null;
    }

    public Customer requestDeletion() {
        if (status != Status.ACTIVE) {
            throw new RuleViolation("CUS-7", "Only an active account can be deleted, and this one is " + status);
        }
        return new Customer(id, subject, name, photo, verifiedPhone, pendingPhone, address, city, arrivalNote, acceptedTermsVersion, Status.DELETION_REQUESTED);
    }

    public Customer reservationsClosed() {
        if (status != Status.DELETION_REQUESTED) {
            throw new RuleViolation("CUS-7", "Only an account being deleted has reservations to close, and this one is " + status);
        }
        return new Customer(id, subject, name, photo, verifiedPhone, pendingPhone, address, city, arrivalNote, acceptedTermsVersion, Status.READY_TO_ERASE);
    }

    /** Erases the personal data once every reservation is withdrawn or cancelled; payment records are kept elsewhere (CUS-7). */
    public Customer erase() {
        if (status != Status.READY_TO_ERASE) {
            throw new RuleViolation("CUS-7", "An account is erased only after its reservations are closed, and this one is " + status);
        }
        return new Customer(id, null, null, null, null, null, null, null, null, null, Status.DELETED);
    }
}
