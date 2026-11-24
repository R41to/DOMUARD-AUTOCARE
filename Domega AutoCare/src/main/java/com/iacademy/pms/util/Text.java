package com.iacademy.pms.util;

import java.util.Locale;

public final class Text {
    private Text() {}
    public static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
    public static String plate(String s) {
        return s.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
    }
    public static String like(String q) {
        return "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
    }
}
