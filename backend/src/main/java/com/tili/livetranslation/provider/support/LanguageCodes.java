package com.tili.livetranslation.provider.support;


/** Maps the app's IT/EN/SQ codes to the formats different vendors expect. */
public final class LanguageCodes {

    private LanguageCodes() {}

    /** "IT" -> "it" */
    public static String iso(String code) {
        return code == null ? null : code.toLowerCase();
    }

    /** "IT" -> "it-IT" (best effort; falls back to the lowercase code). */
    public static String bcp47(String code) {
        if (code == null) return null;
        String c = code.toLowerCase();
        return switch (code.toUpperCase()) {
            case "EN" -> "en-US"; case "ZH" -> "zh-CN"; case "SQ" -> "sq-AL";
            case "UK" -> "uk-UA"; case "EL" -> "el-GR"; case "CS" -> "cs-CZ";
            case "JA" -> "ja-JP"; case "KO" -> "ko-KR"; case "AR" -> "ar-SA";
            default -> c + "-" + code.toUpperCase();
        };
    }

    public static String englishName(String code) {
        return Languages.englishName(code);
    }

    /** "it" / "italian" / "it-IT" -> "IT" (null when unknown). */
    public static String fromAny(String value) {
        return Languages.fromAny(value);
    }

    /** "it-female-1" -> "female" */
    public static String gender(String voiceCode) {
        if (voiceCode == null) return "female";
        return voiceCode.contains("male") && !voiceCode.contains("female") ? "male" : "female";
    }
}
