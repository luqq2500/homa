package com.homa.testsupport;

import java.util.List;
import java.util.Map;

/** Reads what an exporter returned: values are held as plain maps and lists, so a test can ask for them by key. */
public final class Exported {

    private Exported() {}

    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> list(Object value) {
        return (List<Map<String, Object>>) value;
    }
}
