package com.homa.reservation.usecase.port.in;

/** Reminds providers to mark the jobs that ended Completed. Runs on a schedule. */
public interface CompletionReminder {

    /** Returns how many providers were reminded. */
    int remind();
}
