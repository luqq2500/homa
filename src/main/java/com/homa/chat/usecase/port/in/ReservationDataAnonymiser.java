package com.homa.chat.usecase.port.in;

/** Clears the messages of the reservation chats whose retention is over. Runs on a schedule. */
public interface ReservationDataAnonymiser {

    /** Returns how many chats were cleared. */
    int anonymise();
}
