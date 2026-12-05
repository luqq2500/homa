package com.homa.homeowner.usecase;

import com.homa.homeowner.usecase.port.out.HomeownerIEPublisher;
import com.homa.ie.port.HomeownerIE;
import java.util.ArrayList;
import java.util.List;

/** Remembers every event published. */
final class RecordingHomeownerIEPublisher implements HomeownerIEPublisher {

    private final List<HomeownerIE> published = new ArrayList<>();

    @Override
    public void publish(HomeownerIE event) {
        published.add(event);
    }

    List<HomeownerIE> published() {
        return published;
    }
}
