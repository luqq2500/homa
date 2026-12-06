package com.homa.chat.usecase;

import com.homa.chat.domain.Chat;
import com.homa.chat.usecase.port.in.ReservationDataAnonymiser;
import com.homa.chat.usecase.port.out.ChatRepository;
import com.homa.chat.usecase.port.out.MediaStore;
import com.homa.chat.usecase.port.out.OpenReports;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Twelve months after a reservation's chat stopped taking messages, its messages and photos are cleared. A chat of a
 * reservation in an open report is skipped until the report is resolved (Compliance).
 */
public final class AnonymiseExpiredReservationData implements ReservationDataAnonymiser {

    /** No chat is due before it stopped a year ago: twelve months is at least 365 days. */
    private static final Duration SHORTEST_RETENTION = Duration.ofDays(365);

    private final ChatRepository chats;
    private final OpenReports openReports;
    private final MediaStore media;
    private final Clock clock;

    public AnonymiseExpiredReservationData(
            ChatRepository chats, OpenReports openReports, MediaStore media, Clock clock) {
        this.chats = chats;
        this.openReports = openReports;
        this.media = media;
        this.clock = clock;
    }

    @Override
    public int anonymise() {
        Instant now = clock.instant();
        int cleared = 0;
        for (Chat chat : chats.findReservationChatsReadOnlyBy(now.minus(SHORTEST_RETENTION))) {
            boolean inAnOpenReport = openReports.anyOpenAbout(chat.reservationId().orElseThrow());
            List<String> photos = chat.photos();
            if (chat.anonymise(now, inAnOpenReport)) {
                photos.forEach(media::delete);
                chats.save(chat);
                cleared++;
            }
        }
        return cleared;
    }
}
