package com.tili.livetranslation.provider.support;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The set of languages the app offers, with English names used for prompting the LLM translators.
 * Internal codes are uppercase (IT, EN, SQ, …); providers receive the lowercase ISO code.
 * Keep this list in sync with the frontend's src/data/languages.js.
 */
public final class Languages {

    /** ISO-639-1 code (upper) -> English name. Insertion order is the UI order. */
    public static final Map<String, String> NAMES = new LinkedHashMap<>();

    static {
        put("SQ", "Albanian"); put("EN", "English"); put("IT", "Italian"); put("DE", "German");
        put("FR", "French"); put("ES", "Spanish"); put("PT", "Portuguese"); put("NL", "Dutch");
        put("EL", "Greek"); put("RU", "Russian"); put("UK", "Ukrainian"); put("PL", "Polish");
        put("CS", "Czech"); put("SK", "Slovak"); put("SL", "Slovenian"); put("HR", "Croatian");
        put("SR", "Serbian"); put("BS", "Bosnian"); put("MK", "Macedonian"); put("BG", "Bulgarian");
        put("RO", "Romanian"); put("HU", "Hungarian"); put("TR", "Turkish"); put("SV", "Swedish");
        put("NO", "Norwegian"); put("DA", "Danish"); put("FI", "Finnish"); put("ET", "Estonian");
        put("LV", "Latvian"); put("LT", "Lithuanian"); put("CA", "Catalan"); put("AR", "Arabic");
        put("HE", "Hebrew"); put("FA", "Persian"); put("HI", "Hindi"); put("UR", "Urdu");
        put("BN", "Bengali"); put("TA", "Tamil"); put("ID", "Indonesian"); put("MS", "Malay");
        put("VI", "Vietnamese"); put("TH", "Thai"); put("ZH", "Chinese"); put("JA", "Japanese");
        put("KO", "Korean"); put("SW", "Swahili");
    }

    private static void put(String code, String name) {
        NAMES.put(code, name);
    }

    private Languages() {}

    public static Set<String> codes() {
        return NAMES.keySet();
    }

    public static List<String> ordered() {
        return List.copyOf(NAMES.keySet());
    }

    public static boolean isSupported(String code) {
        return code != null && NAMES.containsKey(code.trim().toUpperCase());
    }

    public static String englishName(String code) {
        return code == null ? "" : NAMES.getOrDefault(code.toUpperCase(), code);
    }

    /** Maps a provider's detected language ("it", "italian", "it-IT") to our code, or null. */
    public static String fromAny(String value) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        String upper2 = v.length() >= 2 ? v.substring(0, 2).toUpperCase() : v.toUpperCase();
        if (NAMES.containsKey(upper2)) return upper2;
        // "ukrainian" -> UK, etc.
        for (var e : NAMES.entrySet()) {
            if (e.getValue().equalsIgnoreCase(v)) return e.getKey();
        }
        // common aliases
        return switch (v.toLowerCase()) {
            case "alb", "albanian" -> "SQ";
            case "ell", "gre" -> "EL";
            case "zho", "chi", "cmn" -> "ZH";
            case "nob", "nno" -> "NO";
            default -> null;
        };
    }
}
