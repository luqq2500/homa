package com.homa.provider.domain;

import com.homa.provider.domain.exception.ProviderRuleViolation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A homecare provider: a verified person who runs it, a team of helpers and a payout account. It can be reserved only when the payout
 * account is verified and in the provider's own name and at least one helper is active (SETUP-2). It can close its account
 * only when it has no Requested or Reserved reservation (SETUP-8), and a closed provider cannot be reserved. A provider
 * Support suspended cannot be reserved either, until Support lifts the suspension (REPORT-10).
 */
public final class Provider {

    private final ProviderId id;
    private final String name;
    private final PersonId personId;
    private final SignInSubject signInSubject;
    private final Map<PersonId, HelperStatus> helpers;
    private PayoutAccount payoutAccount;
    private boolean closed;
    private boolean suspended;

    private Provider(
            ProviderId id,
            String name,
            PersonId personId,
            SignInSubject signInSubject,
            List<Helper> helpers,
            PayoutAccount payoutAccount,
            boolean closed,
            boolean suspended) {
        this.id = Objects.requireNonNull(id, "id");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("The provider name is required");
        }
        this.name = name;
        this.personId = Objects.requireNonNull(personId, "personId");
        this.signInSubject = Objects.requireNonNull(signInSubject, "signInSubject");
        this.helpers = new LinkedHashMap<>();
        helpers.forEach(helper -> this.helpers.put(helper.personId(), helper.status()));
        this.payoutAccount = payoutAccount;
        this.closed = closed;
        this.suspended = suspended;
    }

    /** Opens a provider for a verified person. It has no helpers and no payout account yet. */
    public static Provider open(ProviderId id, String name, Person person, SignInSubject signInSubject) {
        return new Provider(id, name, person.id(), signInSubject, List.of(), null, false, false);
    }

    /** Rebuilds a stored provider. */
    public static Provider restore(
            ProviderId id,
            String name,
            PersonId personId,
            SignInSubject signInSubject,
            List<Helper> helpers,
            PayoutAccount payoutAccount,
            boolean closed,
            boolean suspended) {
        return new Provider(id, name, personId, signInSubject, helpers, payoutAccount, closed, suspended);
    }

    /** Adds a verified person to the team, or brings a removed helper back: they were added and verified again. */
    public void addHelper(PersonId person) {
        HelperStatus current = helpers.get(person);
        if (current != null && current != HelperStatus.REMOVED) {
            throw new ProviderRuleViolation("The person is already on the team");
        }
        helpers.put(person, HelperStatus.ACTIVE);
    }

    /** The provider can also work as a helper in their own team (TEAM-2). */
    public void providerJoinsAsHelper() {
        addHelper(personId);
    }

    public void deactivateHelper(PersonId person) {
        requireStatus(person, HelperStatus.ACTIVE, "Only an active helper can be deactivated");
        helpers.put(person, HelperStatus.INACTIVE);
    }

    /** A removed helper is not reactivated: they come back only by being added and verified again (TEAM-4). */
    public void reactivateHelper(PersonId person) {
        if (helpers.get(person) == HelperStatus.REMOVED) {
            throw new ProviderRuleViolation("A removed helper can only come back by being added and verified again");
        }
        requireStatus(person, HelperStatus.INACTIVE, "Only an inactive helper can be reactivated");
        helpers.put(person, HelperStatus.ACTIVE);
    }

    public void removeHelper(PersonId person) {
        HelperStatus current = helpers.get(person);
        if (current == null || current == HelperStatus.REMOVED) {
            throw new ProviderRuleViolation("The person is not on the team");
        }
        helpers.put(person, HelperStatus.REMOVED);
    }

    private void requireStatus(PersonId person, HelperStatus expected, String message) {
        if (helpers.get(person) != expected) {
            throw new ProviderRuleViolation(message);
        }
    }

    /** A new payout account replaces the old one and is Pending until it is verified (SETUP-7). */
    public void changePayoutAccount(AccountReference reference) {
        this.payoutAccount = PayoutAccount.pending(reference);
    }

    /** The payment provider confirmed the account. It counts only if it is held in the provider's own name (SETUP-2). */
    public void verifyPayoutAccount(AccountReference reference, boolean heldByProvider) {
        if (payoutAccount == null || payoutAccount.verified() || !payoutAccount.reference().equals(reference)) {
            throw new ProviderRuleViolation("That payout account is not waiting to be verified");
        }
        if (!heldByProvider) {
            throw new ProviderRuleViolation("The payout account must be in the provider's own name");
        }
        this.payoutAccount = payoutAccount.asVerified();
    }

    /**
     * The provider closes its account. {@code openReservations} is how many Requested or Reserved reservations it has
     * now: it cannot close until they are cancelled or done (SETUP-8).
     */
    public void close(int openReservations) {
        if (closed) {
            throw new ProviderRuleViolation("This provider is already closed");
        }
        if (openReservations > 0) {
            throw new ProviderRuleViolation(
                    "Cancel or finish your open reservations before you close your account. Open now: " + openReservations);
        }
        closed = true;
    }

    /** Whether the person is the provider or on the team, active or not. A removed helper is no longer part of it. */
    public boolean includes(PersonId person) {
        HelperStatus status = helpers.get(person);
        return personId.equals(person) || (status != null && status != HelperStatus.REMOVED);
    }

    /** Support suspended the provider: it cannot be reserved until the suspension is lifted (REPORT-10). */
    public void suspend() {
        if (suspended) {
            throw new ProviderRuleViolation("This provider is already suspended");
        }
        suspended = true;
    }

    public void liftSuspension() {
        if (!suspended) {
            throw new ProviderRuleViolation("This provider is not suspended");
        }
        suspended = false;
    }

    public boolean reservable() {
        return !closed && !suspended && hasAVerifiedPayoutAccount() && activeHelperCount() > 0;
    }

    private boolean hasAVerifiedPayoutAccount() {
        return payoutAccount != null && payoutAccount.verified();
    }

    public int activeHelperCount() {
        return (int) helpers.values().stream().filter(status -> status == HelperStatus.ACTIVE).count();
    }

    public ProviderId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public PersonId personId() {
        return personId;
    }

    public SignInSubject signInSubject() {
        return signInSubject;
    }

    public boolean closed() {
        return closed;
    }

    public boolean suspended() {
        return suspended;
    }

    public Optional<PayoutAccount> payoutAccount() {
        return Optional.ofNullable(payoutAccount);
    }

    public List<Helper> helpers() {
        List<Helper> team = new ArrayList<>();
        helpers.forEach((person, status) -> team.add(new Helper(person, status)));
        return List.copyOf(team);
    }
}
