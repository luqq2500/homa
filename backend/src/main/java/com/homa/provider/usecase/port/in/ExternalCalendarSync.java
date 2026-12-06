package com.homa.provider.usecase.port.in;

import com.homa.provider.usecase.dto.ExternalCalendarSyncRequest;
import com.homa.provider.usecase.dto.ExternalCalendarSyncResponse;

/** Syncs the provider's external calendar; a failed sync keeps the last one and tells the provider (CAL-1, CAL-4). */
public interface ExternalCalendarSync {

    ExternalCalendarSyncResponse sync(ExternalCalendarSyncRequest request);
}
