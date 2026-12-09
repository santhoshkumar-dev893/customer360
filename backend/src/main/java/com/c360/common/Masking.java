package com.c360.common;

/** Masking happens on the server, so unmasked values never reach the browser. */
public final class Masking {
    private Masking() {}

    public static String last4(String v) {
        if (v == null || v.isBlank()) return v;
        var digits = v.replaceAll("\\s", "");
        return digits.length() <= 4 ? "****" : "****" + digits.substring(digits.length() - 4);
    }

    public static String email(String v) {
        if (v == null || !v.contains("@")) return v;
        int at = v.indexOf('@');
        return (at <= 1 ? "*" : v.charAt(0) + "***") + v.substring(at);
    }
}
