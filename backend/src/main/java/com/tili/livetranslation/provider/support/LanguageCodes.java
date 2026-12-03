package com.tili.livetranslation.provider.support;

import java.util.Map;

/** Maps the app's IT/EN/SQ codes to the formats different vendors expect. */
public final class LanguageCodes {

    private static final Map<String, String> BCP47 = Map.of("IT", "it-IT", "EN", "en-US", "SQ", "sq-AL");
    private static final Map<String, String> NAMES = Map.of("IT", "Italian", "EN", "English", "SQ", "Albanian");

    private LanguageCodes() {}

    /** "IT" -> "it" */
    public static String iso(String code) {
        return code == null ? null : code.toLowerCase();
    }

    /** "IT" -> "it-IT" */
    public static String bcp47(String code) {
        return code == null ? null : BCP47.getOrDefault(code.toUpperCase(), code.toLowerCase());
    }

    public static String englishName(String code) {
        return code == null ? "" : NAMES.getOrDefault(code.toUpperCase(), code);
    }

    /** "it" / "italian" / "it-IT" -> "IT" (null when unknown). */
    public static String fromAny(String value) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim().toLowerCase();
        if (v.startsWith("it")) return "IT";
        if (v.startsWith("en")) return "EN";
        if (v.startsWith("sq") || v.startsWith("alb")) return "SQ";
        return null;
    }

    /** "it-female-1" -> "female" */
    public static String gender(String voiceCode) {
        if (voiceCode == null) return "female";
        return voiceCode.contains("male") && !voiceCode.contains("female") ? "male" : "female";
    }
}
