package com.homa.provider.infra.transport.client;

import com.homa.provider.domain.PersonId;
import com.homa.provider.usecase.port.out.ProviderNotifier;
import com.homa.shared.push.PushSender;

/** Tells a provider in the provider app, by push notification. */
public final class PushProviderNotifier implements ProviderNotifier {

    private final PushSender push;

    public PushProviderNotifier(PushSender push) {
        this.push = push;
    }

    @Override
    public void calendarSyncFailed(PersonId person) {
        push.send(person.value(), "Homa could not read one of your calendars. It is using the last calendar it read.");
    }

    @Override
    public void payoutAccountChanged(PersonId person) {
        push.send(person.value(), "Your payout account was changed. If this was not you, contact Homa Support.");
    }
}
