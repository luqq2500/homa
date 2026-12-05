package com.homa.shared.persistence;

/**
 * Something saved a record after this transaction read it, so this transaction's change would overwrite the other
 * one. The first change recorded wins (CHANGE-3, RES-12, RES-13). The loser starts again from what is stored now.
 */
public final class ConcurrentChange extends RuntimeException {

    public ConcurrentChange(String message) {
        super(message);
    }
}
