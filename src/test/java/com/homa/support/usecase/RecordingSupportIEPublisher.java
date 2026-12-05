package com.homa.support.usecase;

import com.homa.ie.port.SupportIE;
import com.homa.support.usecase.port.out.SupportIEPublisher;
import java.util.ArrayList;
import java.util.List;

/** Remembers every event the Support context published. */
final class RecordingSupportIEPublisher implements SupportIEPublisher {

    private final List<SupportIE> published = new ArrayList<>();

    @Override
    public void publish(SupportIE event) {
        published.add(event);
    }

    List<SupportIE> published() {
        return published;
    }

    <T extends SupportIE> List<T> published(Class<T> type) {
        return published.stream().filter(type::isInstance).map(type::cast).toList();
    }
}
