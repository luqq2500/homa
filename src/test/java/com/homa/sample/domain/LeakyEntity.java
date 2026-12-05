package com.homa.sample.domain;

import com.homa.sample.infra.SampleRepository;

/** Fixture: a domain class that imports its own infra. */
public class LeakyEntity {
    SampleRepository repository;
}
