package dev.prism.player;

/**
 * Visualizer FFT frame -> 24 bands with the same mapping VisBridge uses
 * (45 Hz - 14 kHz log-spaced, peak+mean, treble tilt, AGC and smoothing), so a
 * standalone spectrum looks exactly like the one streamed by VisBridge.
 * One instance per source (own player, global mix).
 */
final class FftBands {

    static final int BANDS = 24;

    private final float[] smooth = new float[BANDS];
    private float agcPeak = 0.25f;

    /** rawSampleRate is the Visualizer's samplingRate (milliHertz on most devices). */
    float[] fromFft(byte[] fft, int rawSampleRate) {
        float sampleRateHz = rawSampleRate > 200_000 ? rawSampleRate / 1000f : rawSampleRate;
        int bins = fft.length / 2;
        if (bins < 4) return smooth.clone();

        float[] mags = new float[bins];
        mags[0] = Math.abs(fft[0]) / 128f;
        for (int k = 1; k < bins; k++) {
            float r = fft[2 * k];
            float i = fft[2 * k + 1];
            mags[k] = (float) Math.hypot(r, i) / 128f;
        }
        return mapToBands(mags, fft.length, sampleRateHz);
    }

    private float[] mapToBands(float[] mags, int fftLen, float sampleRateHz) {
        double minFreq = 45.0;
        double maxFreq = Math.min(14000.0, (sampleRateHz / 2f) * 0.92);
        float[] raw = new float[BANDS];
        float frameMax = 0f;

        for (int b = 0; b < BANDS; b++) {
            double f0 = minFreq * Math.pow(maxFreq / minFreq, b / (double) BANDS);
            double f1 = minFreq * Math.pow(maxFreq / minFreq, (b + 1) / (double) BANDS);
            int k0 = Math.max(1, (int) ((f0 * fftLen) / sampleRateHz));
            int k1 = Math.max(k0, Math.min(mags.length - 1, (int) ((f1 * fftLen) / sampleRateHz)));

            float peak = 0f, sum = 0f;
            int cnt = 0;
            for (int k = k0; k <= k1; k++) {
                float m = mags[k];
                if (m > peak) peak = m;
                sum += m;
                cnt++;
            }
            float combined = cnt > 0 ? peak * 0.65f + (sum / cnt) * 0.35f : 0f;
            // subtle high-frequency lift so treble isn't buried under bass
            float tilt = 1f + (b / (float) BANDS) * 0.85f;
            float valLog = (float) Math.log(1f + combined * tilt * 12f);
            raw[b] = valLog;
            if (valLog > frameMax) frameMax = valLog;
        }

        agcPeak = Math.max(0.18f, Math.max(agcPeak * 0.992f, frameMax));
        float normScale = 1f / agcPeak;
        for (int b = 0; b < BANDS; b++) {
            float normalized = frameMax < 0.015f ? 0f
                    : Math.min(1f, Math.max(0f, raw[b] * normScale));
            float prev = smooth[b];
            smooth[b] = normalized > prev
                    ? prev + (normalized - prev) * 0.72f
                    : prev + (normalized - prev) * 0.24f;
            if (smooth[b] < 0.005f) smooth[b] = 0f;
        }
        return smooth.clone();
    }
}
