package com.tili.livetranslation;

import com.tili.livetranslation.domain.ProviderType;
import com.tili.livetranslation.provider.ProviderRegistry;
import com.tili.livetranslation.provider.impl.GoogleFreeTtsProvider;
import com.tili.livetranslation.provider.impl.MyMemoryTranslationProvider;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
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

    @Test
    void myMemoryTranslatesItalianToEnglish() throws Exception {
        String out = myMemory.translate("Buongiorno a tutti", "IT", "EN", Map.of())
                .toCompletableFuture().get(15, TimeUnit.SECONDS);
        assertFalse(out.isBlank());
    }

    @Test
    void translationChainFallsBackAndDeliversAlbanian() throws Exception {
        var chain = registry.translationChain(null, "SQ");
        assertFalse(chain.isEmpty());
        String out = registry.execute(ProviderType.TRANSLATION, chain, null, 30,
                        p -> p.translate("Le reti neurali si ispirano al cervello umano.", "IT", "SQ", Map.of()))
                .get(30, TimeUnit.SECONDS);
        System.out.println("IT->SQ: " + out);
        assertFalse(out.isBlank());
    }

    @Test
    void googleTtsSpeaksAlbanian() throws Exception {
        byte[] mp3 = googleTts.synthesize("Mirëdita të gjithëve, sot do të flasim për rrjetet nervore dhe mësimin e thellë "
                        + "në inteligjencën artificiale, një temë shumë e rëndësishme për studentët e informatikës.", "SQ", "sq-female-1", "mp3")
                .toCompletableFuture().get(20, TimeUnit.SECONDS);
        assertTrue(mp3.length > 2000, "expected MP3 audio, got " + mp3.length + " bytes");
    }
}
