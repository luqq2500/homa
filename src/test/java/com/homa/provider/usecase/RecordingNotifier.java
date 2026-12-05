package com.homa.provider.usecase;

import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import java.util.ArrayList;
import java.util.List;

final class RecordingNotifier implements ProviderNotifier {

    private final List<PersonId> calendarFailures = new ArrayList<>();
    private final List<PersonId> payoutChanges = new ArrayList<>();

    List<PersonId> calendarFailures() {
        return calendarFailures;
    }

    List<PersonId> payoutChanges() {
        return payoutChanges;
    }

    @Override
    public void calendarSyncFailed(PersonId person) {
        calendarFailures.add(person);
    }

    @Override
    public void payoutAccountChanged(PersonId person) {
        payoutChanges.add(person);
    }
}
