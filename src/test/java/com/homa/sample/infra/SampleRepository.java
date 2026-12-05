package com.homa.sample.infra;

import com.homa.kernel.Money;
import com.homa.sample.domain.CleanEntity;
import org.junit.jupiter.api.Assertions;

/** Fixture: infra may use its own domain, the kernel and a framework. */
public class SampleRepository {
    CleanEntity load() {
        Assertions.assertNotNull(Money.ofSen(0));
        return null;
    }
}
