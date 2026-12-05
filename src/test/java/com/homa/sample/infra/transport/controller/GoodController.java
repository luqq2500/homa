package com.homa.sample.infra.transport.controller;

import com.homa.sample.usecase.dto.SampleRequest;
import com.homa.sample.usecase.port.in.SampleUsecase;

/** Fixture: a controller that uses only a usecase interface and a DTO. */
public class GoodController {
    SampleUsecase usecase;

    void handle(SampleRequest request) {
        usecase.run();
    }
}
