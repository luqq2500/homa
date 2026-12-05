package com.homa.reservation.infra.transport.messaging;

import com.homa.reservation.usecase.port.in.CompletionReminder;
import org.springframework.scheduling.annotation.Scheduled;

/** Reminds providers to mark the jobs that ended Completed, on a fixed delay (HANDLE-4). */
public class CompletionReminderSchedule {

    private final CompletionReminder reminder;

    public CompletionReminderSchedule(CompletionReminder reminder) {
        this.reminder = reminder;
    }

    @Scheduled(fixedDelayString = "${homa.reservation.reminder-delay:PT1M}")
    public void run() {
        reminder.remind();
    }
}
