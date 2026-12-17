package dev.prism.player;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.util.Log;

/**
 * Captures the phone's media sound (with the system's one-time consent) and
 * turns it into 24 spectrum bands with our own FFT. No helper app needed.
 */
public class AudioCapture {

    public interface Listener {
        void onBands(float[] bands);
        void onState(boolean on);
    }

    public static final int REQUEST = 9;
    private static final int RATE = 44100;
    private static final int N = 1024;
    private static final int BANDS = 24;
    private static final float SENS_DB_PER_BAND = 1.2f;
    private static final float SPEC_RANGE_DB = 55f;

    private final Activity activity;
    private final Listener listener;
    private MediaProjection projection;
    private volatile AudioRecord record;
    private Thread thread;
    private volatile boolean running;
    private boolean active;

    public AudioCapture(Activity a, Listener l) {
        activity = a;
        listener = l;
    }

    public void request() {
        MediaProjectionManager mpm = (MediaProjectionManager) activity.getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        activity.startActivityForResult(mpm.createScreenCaptureIntent(), REQUEST);
    }

    public void onResult(int code, Intent data) {
        if (code != Activity.RESULT_OK || data == null) return;
        // Android 14+ only hands out a projection while a mediaProjection foreground
        // service is running; the service starts asynchronously, so retry briefly
        // instead of asking before it is up (getMediaProjection would return null)
        if (Build.VERSION.SDK_INT >= 34) PrismService.startCapture(activity);
        acquire(code, data, 0);
    }

    private void acquire(int code, Intent data, int attempt) {
        MediaProjectionManager mpm = (MediaProjectionManager) activity.getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        MediaProjection p = null;
        try {
            p = mpm.getMediaProjection(code, data);
        } catch (Exception e) {
            Log.e("Prism", "getMediaProjection failed (attempt " + attempt + ")", e);
        }
        if (p != null) {
            projection = p;
            start();
            return;
        }
        if (attempt >= 20) {
            Log.e("Prism", "capture: no projection after retries");
            listener.onState(false);
            return;
        }
        new android.os.Handler(android.os.Looper.getMainLooper())
                .postDelayed(() -> acquire(code, data, attempt + 1), 100);
    }

    private void start() {
        stopRecord();
        MediaProjection p = projection;
        if (p == null) {
            listener.onState(false);
            return;
        }
        try {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioPlaybackCaptureConfiguration config = new AudioPlaybackCaptureConfiguration.Builder(p)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build();
            record = new AudioRecord.Builder()
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(min * 2, 8192))
                    .setAudioPlaybackCaptureConfig(config)
                    .build();
            record.startRecording();
            running = true;
            active = true;
            thread = new Thread(this::loop, "capture");
            thread.start();
            listener.onState(true);
        } catch (Exception e) {
            Log.e("Prism", "capture failed", e);
            listener.onState(false);
            if (Build.VERSION.SDK_INT >= 34) PrismService.stopCapture(activity);
        }
    }

    /** Stops the record and its thread, keeping the projection for a restart. */
    private void stopRecord() {
        running = false;
        // stop() unblocks a pending read, so the worker ends before the record is released
        if (record != null) {
            try {
                record.stop();
            } catch (Exception ignored) { }
        }
        if (thread != null) {
            try {
                thread.join(500);
            } catch (InterruptedException ignored) { }
            thread = null;
        }
        if (record != null) {
            try {
                record.release();
            } catch (Exception ignored) { }
            record = null;
        }
    }

    public void stop() {
        stopRecord();
        if (projection != null) {
            try {
                projection.stop();
            } catch (Exception ignored) { }
            projection = null;
        }
        boolean was = active;
        active = false;
        listener.onState(false);
        if (was && Build.VERSION.SDK_INT >= 34) PrismService.stopCapture(activity);
    }

    private void loop() {
        short[] buffer = new short[N];
        double[] re = new double[N];
        double[] im = new double[N];
        // one shared reference for the whole spectrum (slow to fall): keeps the
        // loudness dynamics of a kick instead of flattening every band separately
        double ref = -120;
        while (running) {
            AudioRecord r = record;
            if (r == null) break;
            int read;
            try {
                read = r.read(buffer, 0, N);
            } catch (Exception e) {
                break; // released under us while stopping
            }
            if (!running) break;
            if (read < N) continue;

            for (int i = 0; i < N; i++) {
                double window = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (N - 1));
                re[i] = buffer[i] * window;
                im[i] = 0;
            }
            fft(re, im);

            double[] db = new double[BANDS];
            double loudest = -120;
            for (int b = 0; b < BANDS; b++) {
                int lo = Math.max(1, (int) Math.pow(N / 2.0, b / (double) BANDS));
                int hi = Math.max(lo + 1, (int) Math.pow(N / 2.0, (b + 1) / (double) BANDS));
                double sum = 0;
                int count = 0;
                for (int i = lo; i < Math.min(hi, N / 2); i++) {
                    double m = Math.sqrt(re[i] * re[i] + im[i] * im[i]) / (N / 2.0);
                    sum += m * m;
                    count++;
                }
                double rms = count == 0 ? 0 : Math.sqrt(sum / count);
                // tilt by band: music falls off with frequency, so lift the highs
                db[b] = 20 * Math.log10(rms + 1e-7) + b * SENS_DB_PER_BAND;
                loudest = Math.max(loudest, db[b]);
            }
            ref = Math.max(loudest, ref - 0.5);
            float[] bands = new float[BANDS];
            for (int b = 0; b < BANDS; b++) {
                bands[b] = (float) Math.max(0, Math.min(1,
                        (db[b] - (ref - SPEC_RANGE_DB)) / SPEC_RANGE_DB));
            }
            listener.onBands(bands);
        }
    }

    private static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2 * Math.PI / len;
            double wr = Math.cos(ang), wi = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double cr = 1, ci = 0;
                for (int k = 0; k < len / 2; k++) {
                    double ur = re[i + k], ui = im[i + k];
                    double vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci;
                    double vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr;
                    re[i + k] = ur + vr;
                    im[i + k] = ui + vi;
                    re[i + k + len / 2] = ur - vr;
                    im[i + k + len / 2] = ui - vi;
                    double ncr = cr * wr - ci * wi;
                    ci = cr * wi + ci * wr;
                    cr = ncr;
                }
            }
        }
    }
}
