package com.homa.shared.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** The few conversions every repository needs between Java and its rows. */
public final class Rows {

    private Rows() {}

    public static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    public static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    /**
     * A save that expects to change exactly one stored row did not: someone else changed or created it first, so this
     * change would overwrite theirs. The first change recorded wins (CHANGE-3, RES-12, RES-13).
     */
    public static void requireOneRow(int changed, String what) {
        if (changed != 1) {
            throw new ConcurrentChange(what + " was changed by someone else first");
        }
    }
}
