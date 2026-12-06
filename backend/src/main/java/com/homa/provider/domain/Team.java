package com.homa.provider.domain;

import com.homa.provider.domain.exception.RuleViolation;
import java.util.ArrayList;
import java.util.List;

/**
 * A provider's helpers, each Active, Inactive or Removed (PRV-11 to PRV-14). Only active helpers can be reserved
 * (PRV-13). The owner can be a helper too (PRV-12).
 */
public record Team(List<Member> members) {

    public enum Status {
        ACTIVE,
        INACTIVE,
        REMOVED
    }

    public record Member(Person person, Status status) {}

    public Team {
        members = List.copyOf(members);
    }

    public static Team empty() {
        return new Team(List.of());
    }

    /** A helper who is verified, of age and has agreed to the privacy notice (see {@link Person#helper}) joins as Active. */
    public Team add(Person helper) {
        if (find(helper.id()) >= 0) {
            throw new RuleViolation("PRV-14", "Person " + helper.id() + " is already in the team; a removed helper comes back only by being added and verified again");
        }
        List<Member> next = new ArrayList<>(members);
        next.add(new Member(helper, Status.ACTIVE));
        return new Team(next);
    }

    /** The owner works as a helper in their own team (PRV-12). */
    public Team addOwner(Person owner) {
        return add(owner);
    }

    /** A member's person changed, for example a new face photo was verified (PRV-3). */
    public Team update(Person person) {
        int index = indexOf(person.id());
        List<Member> next = new ArrayList<>(members);
        next.set(index, new Member(person, members.get(index).status()));
        return new Team(next);
    }

    public int activeHelpers() {
        return (int) members.stream().filter(m -> m.status() == Status.ACTIVE).count();
    }

    public Team deactivate(String personId, int minimumHelpers) {
        requireActiveHelpersStayAtOrAbove(minimumHelpers, personId, "deactivated");
        return with(personId, Status.INACTIVE);
    }

    public Team remove(String personId, int minimumHelpers) {
        requireActiveHelpersStayAtOrAbove(minimumHelpers, personId, "removed");
        return with(personId, Status.REMOVED);
    }

    /** An inactive helper comes back; a removed helper can't (PRV-14). */
    public Team reactivate(String personId) {
        Member member = members.get(indexOf(personId));
        if (member.status() == Status.REMOVED) {
            throw new RuleViolation("PRV-14", "A removed helper can only come back by being added and verified again");
        }
        return with(personId, Status.ACTIVE);
    }

    /** Deactivating or removing is refused if the active helpers would fall below the provider's minimum helpers (PRV-15). */
    private void requireActiveHelpersStayAtOrAbove(int minimumHelpers, String personId, String what) {
        Member member = members.get(indexOf(personId));
        int activeAfter = activeHelpers() - (member.status() == Status.ACTIVE ? 1 : 0);
        if (activeAfter < minimumHelpers) {
            throw new RuleViolation("PRV-15", "Helper " + personId + " can't be " + what + ": the active helpers would fall to " + activeAfter
                    + ", below the minimum of " + minimumHelpers);
        }
    }

    private Team with(String personId, Status status) {
        int index = indexOf(personId);
        List<Member> next = new ArrayList<>(members);
        next.set(index, new Member(members.get(index).person(), status));
        return new Team(next);
    }

    private int indexOf(String personId) {
        int index = find(personId);
        if (index < 0) {
            throw new RuleViolation("PRV-13", "Person " + personId + " is not in the team");
        }
        return index;
    }

    private int find(String personId) {
        for (int i = 0; i < members.size(); i++) {
            if (members.get(i).person().id().equals(personId)) {
                return i;
            }
        }
        return -1;
    }
}
