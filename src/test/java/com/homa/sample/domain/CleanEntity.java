package com.homa.sample.domain;

import com.homa.kernel.Money;

/** Fixture: a domain class that imports only the kernel. */
public class CleanEntity {
    Money price() {
        return Money.ofRinggit(1);
    }
}
