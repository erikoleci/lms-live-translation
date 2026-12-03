package com.tili.livetranslation.provider.support;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** PCM16 little-endian mono helpers. */
public final class Wav {

    private Wav() {}

    public static byte[] header(int dataLength, int sampleRate) {
        ByteBuffer b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + dataLength).put("WAVE".getBytes());
        b.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(sampleRate).putInt(sampleRate * 2).putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(dataLength);
        return b.array();
    }

    public static byte[] wrap(byte[] pcm, int sampleRate) {
        byte[] out = new byte[44 + pcm.length];
        System.arraycopy(header(pcm.length, sampleRate), 0, out, 0, 44);
        System.arraycopy(pcm, 0, out, 44, pcm.length);
        return out;
    }

    /** Root-mean-square level of a PCM16 chunk, 0..1. */
    public static double rms(byte[] pcm) {
        int samples = pcm.length / 2;
        if (samples == 0) return 0;
        double sum = 0;
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            short s = (short) ((pcm[i] & 0xff) | (pcm[i + 1] << 8));
            sum += (double) s * s;
        }
        return Math.sqrt(sum / samples) / 32768.0;
    }

    public static long durationMs(long pcmBytes, int sampleRate) {
        return pcmBytes * 1000L / (2L * sampleRate);
    }
}
