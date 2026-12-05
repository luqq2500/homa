package com.homa.provider.usecase;

import com.homa.ie.port.ProviderIE;
import com.homa.provider.usecase.port.out.ProviderIEPublisher;
import java.util.ArrayList;
import java.util.List;

final class RecordingPublisher implements ProviderIEPublisher {

    private final List<ProviderIE> published = new ArrayList<>();

    @Override
    public void publish(ProviderIE event) {
        published.add(event);
    }

    List<ProviderIE> all() {
        return published;
    }

    <T extends ProviderIE> List<T> of(Class<T> type) {
        return published.stream().filter(type::isInstance).map(type::cast).toList();
    }

    <T extends ProviderIE> T last(Class<T> type) {
        List<T> found = of(type);
        return found.get(found.size() - 1);
    }
}
