package com.homa.provider.domain;

import com.homa.provider.domain.exception.RuleViolation;

/**
 * A homecare provider run by one owner (PRV-1). It can be reserved only with a verified payout account in the owner's
 * name and at least one active helper (PRV-8), and not while suspended (RPT-12) or closed (PRV-10).
 */
public record Provider(String id, String subject, Person owner, PayoutAccount payoutAccount, boolean suspended, boolean closed) {

    /** A provider opens once its owner is verified. One Google or Apple account holds one provider (PRV-2). */
    public static Provider open(String id, String subject, Person owner) {
        return new Provider(id, subject, owner, null, false, false);
    }

    /** The owner's person changed, for example a new face photo was verified (PRV-3). */
    public Provider withOwner(Person newOwner) {
        return new Provider(id, subject, newOwner, payoutAccount, suspended, closed);
    }

    /** A changed payout account waits to be verified; payouts wait with it (PRV-9). */
    public Provider changePayoutAccount(String accountReference) {
        return new Provider(id, subject, owner, new PayoutAccount(accountReference, false), suspended, closed);
    }

    /**
     * The payment provider checked whether the account is in the name on the owner's MyKad (PRV-5). Only a match makes it
     * verified, and only for the account the provider has now: the check of an older account changes nothing.
     */
    public Provider payoutAccountChecked(String accountReference, boolean holderMatchesOwner) {
        boolean current = payoutAccount != null && payoutAccount.reference().equals(accountReference);
        if (!current || !holderMatchesOwner) {
            return this;
        }
        return new Provider(id, subject, owner, new PayoutAccount(accountReference, true), suspended, closed);
    }

    public boolean hasVerifiedPayoutAccount() {
        return payoutAccount != null && payoutAccount.verified();
    }

    public boolean isReservable(Team team) {
        return hasVerifiedPayoutAccount() && team.activeHelpers() >= 1 && !suspended && !closed;
    }

    public Provider suspend() {
        return new Provider(id, subject, owner, payoutAccount, true, closed);
    }

    /** Lifting makes the provider reservable again at once, as long as PRV-8 still holds (RPT-12). */
    public Provider liftSuspension() {
        return new Provider(id, subject, owner, payoutAccount, false, closed);
    }

    public Provider close(int openReservations) {
        if (openReservations > 0) {
            throw new RuleViolation("PRV-10", "A provider with " + openReservations + " Requested or Reserved reservations can't close");
        }
        return new Provider(id, subject, owner, payoutAccount, suspended, true);
    }
}
