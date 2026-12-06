package com.homa.reservation.usecase.port.in;

import com.homa.reservation.usecase.dto.CompletionReminderRequest;
import com.homa.reservation.usecase.dto.CompletionReminderResponse;

/** Reminds providers at the job end and 2 hours later until they mark a reservation Completed (RES-21). Runs on a schedule. */
public interface CompletionReminder {

    CompletionReminderResponse remind(CompletionReminderRequest request);
}
