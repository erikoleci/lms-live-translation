package com.tili.livetranslation.provider.support;

import java.util.Map;

/**
 * Rough list-price estimates used for cost limits and usage statistics (spec 11/12).
 * Units: characters for TRANSLATION/TTS, milliseconds of audio for STT.
 * Free/local providers are 0.
 */
public final class ProviderCosts {

    /** cents per 1,000,000 units */
    private static final Map<String, Long> CENTS_PER_MILLION = Map.of(
            "OPENAI_TRANSLATION", 30L,      // gpt-4o-mini, ~chars->tokens
            "AZURE_TRANSLATOR", 1_000L,     // $10 / 1M chars
            "OPENAI_TTS", 1_500L,           // $15 / 1M chars
            "AZURE_TTS", 1_600L,            // $16 / 1M chars
            "OPENAI_WHISPER", 10L,          // $0.006 / min = 0.6 cent / 60,000 ms
            "AZURE_SPEECH", 28L             // $1 / hour    = 100 cents / 3,600,000 ms
    );

    private ProviderCosts() {}

    public static boolean isPaid(String providerCode) {
        return CENTS_PER_MILLION.getOrDefault(providerCode, 0L) > 0;
    }

    public static long estimateCents(String providerCode, long units) {
        long rate = CENTS_PER_MILLION.getOrDefault(providerCode, 0L);
        if (rate == 0 || units <= 0) return 0;
        long cents = (rate * units + 999_999) / 1_000_000;
        return Math.max(1, cents);
    }
}
