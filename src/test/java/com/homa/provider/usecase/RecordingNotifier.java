package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.port.out.OwnerNotifier;
import java.util.ArrayList;
import java.util.List;

final class RecordingNotifier implements OwnerNotifier {

    private final List<PersonId> calendarFailures = new ArrayList<>();
    private final List<PersonId> payoutChanges = new ArrayList<>();

    List<PersonId> calendarFailures() {
        return calendarFailures;
    }

    List<PersonId> payoutChanges() {
        return payoutChanges;
    }

    @Override
    public void calendarSyncFailed(PersonId owner) {
        calendarFailures.add(owner);
    }

    @Override
    public void payoutAccountChanged(PersonId owner) {
        payoutChanges.add(owner);
    }
}
