package com.homa.sample.usecase;

import com.homa.sample.usecase.port.in.SampleCreatedIEHandler;

/** Fixture: a handler implementation outside usecase/ie. */
public class MisplacedHandler implements SampleCreatedIEHandler {
    @Override
    public void handle() {}
}
