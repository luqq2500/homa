package com.homa.customer.usecase;

import com.homa.customer.usecase.port.out.CustomerIEPublisher;
import com.homa.ie.port.CustomerIE;
import java.util.ArrayList;
import java.util.List;

/** Remembers every event published. */
final class RecordingCustomerIEPublisher implements CustomerIEPublisher {

    private final List<CustomerIE> published = new ArrayList<>();

    @Override
    public void publish(CustomerIE event) {
        published.add(event);
    }

    List<CustomerIE> published() {
        return published;
    }

    <T extends CustomerIE> List<T> published(Class<T> type) {
        return published.stream().filter(type::isInstance).map(type::cast).toList();
    }

    void clear() {
        published.clear();
    }
}
