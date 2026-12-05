package com.homa.reservation.domain;

import java.time.Duration;

/** Says a stretch of time or a count the way a person would: "2 hours", "1 hour 15 minutes", "1 helper". */
final class Words {

    private Words() {}

    static String describe(Duration span) {
        long hours = span.toHours();
        long minutes = span.toMinutesPart();
        String hourText = hours == 0 ? "" : hours + (hours == 1 ? " hour" : " hours");
        String minuteText = minutes == 0 ? "" : minutes + (minutes == 1 ? " minute" : " minutes");
        return (hourText + " " + minuteText).trim();
    }

    static String count(long number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }
}
