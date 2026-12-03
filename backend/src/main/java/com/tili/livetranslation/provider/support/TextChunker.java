package com.tili.livetranslation.provider.support;

import java.util.ArrayList;
import java.util.List;

/** Splits text at sentence/word boundaries into chunks no longer than maxLen. */
public final class TextChunker {

    private TextChunker() {}

    public static List<String> split(String text, int maxLen) {
        List<String> out = new ArrayList<>();
        String remaining = text.trim();
        while (remaining.length() > maxLen) {
            int cut = lastBreak(remaining, maxLen, ".!?;:");
            if (cut <= 0) cut = lastBreak(remaining, maxLen, ", ");
            if (cut <= 0) cut = maxLen;
            out.add(remaining.substring(0, cut).trim());
            remaining = remaining.substring(cut).trim();
        }
        if (!remaining.isEmpty()) out.add(remaining);
        return out;
    }

    private static int lastBreak(String s, int maxLen, String chars) {
        for (int i = Math.min(maxLen, s.length()) - 1; i > maxLen / 3; i--) {
            if (chars.indexOf(s.charAt(i)) >= 0) return i + 1;
        }
        return -1;
    }
}
