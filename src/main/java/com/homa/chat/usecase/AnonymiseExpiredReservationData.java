package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.port.in.ReservationDataAnonymiser;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.OpenReports;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Twelve months after a reservation's chat stopped taking messages, its messages and photos are cleared. A chat of a
 * reservation in an open report is skipped until the report is resolved (Compliance).
 */
public final class AnonymiseExpiredReservationData implements ReservationDataAnonymiser {

    /** No chat is due before it stopped a year ago: twelve months is at least 365 days. */
    private static final Duration SHORTEST_RETENTION = Duration.ofDays(365);

    private final ChatRepository chats;
    private final OpenReports openReports;
    private final Clock clock;

    public AnonymiseExpiredReservationData(ChatRepository chats, OpenReports openReports, Clock clock) {
        this.chats = chats;
        this.openReports = openReports;
        this.clock = clock;
    }

    @Override
    public int anonymise() {
        Instant now = clock.instant();
        int cleared = 0;
        for (Chat chat : chats.findReservationChatsReadOnlyBy(now.minus(SHORTEST_RETENTION))) {
            boolean inAnOpenReport = openReports.anyOpenAbout(chat.reservationId().orElseThrow());
            if (chat.anonymise(now, inAnOpenReport)) {
                chats.save(chat);
                cleared++;
            }
        }
        return cleared;
    }
}
