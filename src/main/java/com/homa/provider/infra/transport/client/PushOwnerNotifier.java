package com.homa.provider.infra.transport.client;

import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.port.out.OwnerNotifier;
import com.homa.shared.push.PushSender;

/** Tells an owner in the provider app, by push notification. */
public final class PushOwnerNotifier implements OwnerNotifier {

    private final PushSender push;

    public PushOwnerNotifier(PushSender push) {
        this.push = push;
    }

    @Override
    public void calendarSyncFailed(PersonId owner) {
        push.send(owner.value(), "Homa could not read one of your calendars. It is using the last calendar it read.");
    }

    @Override
    public void payoutAccountChanged(PersonId owner) {
        push.send(owner.value(), "Your payout account was changed. If this was not you, contact Homa Support.");
    }
}
