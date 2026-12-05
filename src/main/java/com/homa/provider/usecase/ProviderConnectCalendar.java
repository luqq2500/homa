package com.homa.provider.usecase;

import com.homa.provider.domain.CalendarConnection;
import com.homa.provider.domain.CalendarSync;
import com.homa.provider.domain.Provider;
import com.homa.provider.usecase.dto.ConnectCalendarRequest;
import com.homa.provider.usecase.port.in.CalendarConnector;
import com.homa.provider.usecase.port.out.CalendarSyncRepository;
import com.homa.provider.usecase.port.out.ExternalCalendarReader;

/** The provider connects an external calendar, so its events make that time unavailable (OFFER-4). */
public final class ProviderConnectCalendar implements CalendarConnector {

    private final SignedInProviders signedIn;
    private final ExternalCalendarReader reader;
    private final CalendarSyncRepository calendars;

    public ProviderConnectCalendar(
            SignedInProviders signedIn, ExternalCalendarReader reader, CalendarSyncRepository calendars) {
        this.signedIn = signedIn;
        this.reader = reader;
        this.calendars = calendars;
    }

    @Override
    public void connect(ConnectCalendarRequest request) {
        Provider provider = signedIn.providerOf(request.signInProvider(), request.signInSubject());
        CalendarConnection calendar = reader.connect(request.authorizationCode());
        CalendarSync sync =
                calendars.findByProviderId(provider.id()).orElseGet(() -> CalendarSync.notConnected(provider.id()));

        sync.connect(calendar);

        calendars.save(sync);
    }
}
