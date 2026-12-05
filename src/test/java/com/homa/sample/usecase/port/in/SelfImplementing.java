package com.homa.sample.usecase.port.in;

/** Fixture: an interface with its implementation in the same file. */
public interface SelfImplementing {
    void run();

    class Impl implements SelfImplementing {
        @Override
        public void run() {}
    }
}
