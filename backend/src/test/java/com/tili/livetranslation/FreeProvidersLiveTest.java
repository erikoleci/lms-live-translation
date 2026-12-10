package com.tili.livetranslation;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.provider.impl.GoogleFreeTtsProvider;
import com.tili.livetranslation.provider.impl.MyMemoryTranslationProvider;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Calls the real free providers over the internet (only when ZANA_LIVE_PROVIDER_TESTS=true, e.g. in CI),
 * to make sure the adapters still match the services' response formats.
 */
@QuarkusTest
@EnabledIfEnvironmentVariable(named = "ZANA_LIVE_PROVIDER_TESTS", matches = "true")
class FreeProvidersLiveTest {

    @Inject
    MyMemoryTranslationProvider myMemory;

    @Inject
    GoogleFreeTtsProvider googleTts;

    @Inject
    ProviderRegistry registry;

    /** Free providers share an IP in CI and hit daily quotas; a rate-limit is not a regression. */
    private static <T> T orSkip(java.util.concurrent.CompletableFuture<T> f, long seconds) {
        try {
            return f.get(seconds, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            String msg = String.valueOf(e.getMessage()) + e;
            if (msg.contains("429") || msg.toUpperCase().contains("MYMEMORY WARNING") || msg.contains("quota")
                    || msg.contains("TOO MANY") || msg.contains("403")) {
                Assumptions.abort("Free provider rate-limited in CI: " + msg);
            }
            throw new RuntimeException(e);
        }
    }

    @Test
    void myMemoryTranslatesItalianToEnglish() throws Exception {
        String out = orSkip(myMemory.translate("Buongiorno a tutti", "IT", "EN", Map.of()).toCompletableFuture(), 15);
        assertFalse(out.isBlank());
    }

    @Test
    void translationChainFallsBackAndDeliversAlbanian() throws Exception {
        var chain = registry.translationChain(null, "SQ");
        assertFalse(chain.isEmpty());
        String out = orSkip(registry.execute(ProviderType.TRANSLATION, chain, null, 30,
                        p -> p.translate("Le reti neurali si ispirano al cervello umano.", "IT", "SQ", Map.of())), 30);
        System.out.println("IT->SQ: " + out);
        assertFalse(out.isBlank());
    }

    @Test
    void googleTtsSpeaksAlbanian() throws Exception {
        byte[] mp3 = orSkip(googleTts.synthesize("Mirëdita të gjithëve, sot do të flasim për rrjetet nervore dhe mësimin e thellë "
                        + "në inteligjencën artificiale, një temë shumë e rëndësishme për studentët e informatikës.", "SQ", "sq-female-1", "mp3")
                .toCompletableFuture(), 20);
        assertTrue(mp3.length > 2000, "expected MP3 audio, got " + mp3.length + " bytes");
    }
}
