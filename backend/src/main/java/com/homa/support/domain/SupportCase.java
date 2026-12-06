package com.homa.support.domain;

import com.homa.support.domain.exception.RuleViolation;
import java.time.Instant;

/**
 * Something Support has to do, opened in the Console and emailed to Support (SUP-2): a report, a refund or transfer that
 * failed, or a customer's data request. A closed case's outcome and note can't be changed (SUP-7).
 */
public record SupportCase(
        String id, Type type, String reservationId, String subjectId, Instant openedAt, String outcome, Instant closedAt, String closingNote) {

    public enum Type {
        REPORT,
        REFUND_FAILED,
        TRANSFER_FAILED,
        DATA_REQUEST
    }

    public static SupportCase open(String id, Type type, String reservationId, String subjectId, Instant now) {
        return new SupportCase(id, type, reservationId, subjectId, now, null, null, null);
    }

    public boolean isClosed() {
        return closedAt != null;
    }

    /** Support resolved the case's report by choosing its outcome (SUP-5). */
    public SupportCase resolvedWith(String chosenOutcome) {
        if (type != Type.REPORT) {
            throw new RuleViolation("SUP-5", "Only a report case is resolved by an outcome");
        }
        requireOpen();
        return new SupportCase(id, type, reservationId, subjectId, openedAt, chosenOutcome, null, null);
    }

    /** Support closes the case with a note; a report case is closed once its report is resolved (SUP-7). */
    public SupportCase close(String note, Instant now) {
        requireOpen();
        if (note == null || note.isBlank()) {
            throw new RuleViolation("SUP-7", "Support closes a case with a note");
        }
        if (type == Type.REPORT && outcome == null) {
            throw new RuleViolation("SUP-5", "Resolve the report before closing its case");
        }
        return new SupportCase(id, type, reservationId, subjectId, openedAt, outcome, now, note);
    }

    private void requireOpen() {
        if (isClosed()) {
            throw new RuleViolation("SUP-7", "A closed case's outcome and note can't be changed");
        }
    }
}
