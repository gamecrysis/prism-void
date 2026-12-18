package dev.prism.player;

import android.content.ContentUris;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.audiofx.Visualizer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Plays the phone's music and publishes it as a media session like any player's. */
public class LocalPlayer {

    private final Context ctx;
    private final MediaPlayer mp = new MediaPlayer();
    private final MediaSession session;
    private final List<Track> queue = new ArrayList<>();
    private int index = -1;
    private Visualizer visualizer;
    private int sessionId;
    private static volatile float[] lastBands = new float[FftBands.BANDS];
    private final FftBands fftBands = new FftBands();

    public static float[] lastBands() {
        return lastBands;
    }
    private final AudioManager audio;
    private final AudioFocusRequest focusRequest;
    public static final int REPEAT_NONE = 0, REPEAT_ALL = 1, REPEAT_ONE = 2;
    private int repeatMode = REPEAT_NONE;
    private boolean shuffle = false;
    private Track current;
    private Runnable onChange;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService artPool = Executors.newSingleThreadExecutor();

    public Track current() {
        return current;
    }

    public void setOnChange(Runnable r) {
        onChange = r;
    }

    public void pause() {
        try {
            if (mp.isPlaying()) mp.pause();
        } catch (Exception ignored) { }
        audio.abandonAudioFocusRequest(focusRequest);
        // free the audio effect while paused: two Visualizers fight for one slot
        detachVisualizer();
        state(PlaybackState.STATE_PAUSED);
    }

    public void resume() {
        if (current == null) return;
        try {
            audio.requestAudioFocus(focusRequest);
            if (!mp.isPlaying()) mp.start();
            attachVisualizer();
        } catch (Exception ignored) { }
        state(PlaybackState.STATE_PLAYING);
    }

    public interface Spectrum {
        void onSpectrum(float[] bands);
    }

    private Spectrum spectrumListener;

    public void setSpectrumListener(Spectrum l) {
        spectrumListener = l;
    }

    public boolean visualizerActive() {
        return visualizer != null;
    }

    public boolean isPlaying() {
        try {
            return mp.isPlaying();
        } catch (Exception e) {
            return false;
        }
    }

    /** Shuffle and repeat are read by the app directly: no custom actions needed. */
    public int currentRepeat() {
        return repeatMode;
    }

    public boolean shuffleEnabled() {
        return shuffle;
    }

    public boolean isSession(MediaSession.Token token) {
        return session.getSessionToken().equals(token);
    }

    public void toggleRepeat() {
        repeatMode = repeatMode == REPEAT_NONE ? REPEAT_ALL : repeatMode == REPEAT_ALL ? REPEAT_ONE : REPEAT_NONE;
        state(mp.isPlaying() ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED);
    }

    public void toggleShuffle() {
        shuffle = !shuffle;
        state(mp.isPlaying() ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED);
    }

    public LocalPlayer(Context c) {
        ctx = c.getApplicationContext();
        audio = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                .setOnAudioFocusChangeListener(change -> {
                    if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        pause();
                    } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                        mp.setVolume(0.3f, 0.3f);
                    } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                        mp.setVolume(1f, 1f);
                        resume();
                    }
                })
                .build();
        try {
            // a session of our own, so the Visualizer has something valid to attach to
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            sessionId = am.generateAudioSessionId();
            mp.setAudioSessionId(sessionId);
        } catch (Exception ignored) { }
        session = new MediaSession(ctx, "Prism Player");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { mp.start(); state(PlaybackState.STATE_PLAYING); }
            @Override public void onPause() { if (mp.isPlaying()) mp.pause(); state(PlaybackState.STATE_PAUSED); }
            @Override public void onSkipToNext() { next(); }
            @Override public void onSkipToPrevious() { previous(); }
            @Override public void onSkipToQueueItem(long id) { index = (int) id; load(); }
            @Override public void onSeekTo(long pos) {
                mp.seekTo((int) pos);
                state(mp.isPlaying() ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED);
            }
        });
        session.setActive(true);
        mp.setOnCompletionListener(p -> onComplete());
    }

    public MediaSession session() {
        return session;
    }

    public void play(List<Track> list, int i) {
        queue.clear();
        queue.addAll(list);
        index = i;
        load();
    }

    public void next() {
        if (queue.isEmpty()) return;
        index = (index + 1) % queue.size();
        load();
    }

    public void previous() {
        if (queue.isEmpty()) return;
        if (mp.getCurrentPosition() > 3000) {
            mp.seekTo(0);
            return;
        }
        index = (index - 1 + queue.size()) % queue.size();
        load();
    }

    public void stop() {
        detachVisualizer();
        try {
            mp.stop();
            mp.reset();
        } catch (Exception ignored) { }
        session.setActive(false);
    }

    /** Frees the player, the visualizer, the session and the cover thread for good. */
    public void release() {
        detachVisualizer();
        artPool.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        try {
            mp.stop();
        } catch (Exception ignored) { }
        try {
            mp.release();
        } catch (Exception ignored) { }
        try {
            session.setActive(false);
            session.release();
        } catch (Exception ignored) { }
    }

    private void attachVisualizer() {
        try {
            detachVisualizer();
            visualizer = new Visualizer(mp.getAudioSessionId());
            visualizer.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer v, byte[] wave, int rate) { }
                @Override public void onFftDataCapture(Visualizer v, byte[] fft, int rate) {
                    Spectrum l = spectrumListener;
                    if (l == null) return;
                    float[] bands = fftBands.fromFft(fft, rate);
                    if (bands == null) return;
                    lastBands = bands;
                    l.onSpectrum(bands);
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true);
            visualizer.setEnabled(true);
            android.util.Log.i("Prism", "visualizer ready");
        } catch (Exception e) {
            android.util.Log.e("Prism", "visualizer failed", e);
        }
    }

    private void detachVisualizer() {
        if (visualizer == null) return;
        try {
            visualizer.setEnabled(false);
            visualizer.release();
        } catch (Exception ignored) { }
        visualizer = null;
    }

    private void load() {
        if (index < 0 || index >= queue.size()) return;
        Track t = queue.get(index);
        current = t;
        try {
            mp.reset();
            if (sessionId != 0) mp.setAudioSessionId(sessionId);
            Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, t.id);
            mp.setDataSource(ctx, uri);
            // asynchronous prepare: a slow file must not block the UI thread
            mp.setOnPreparedListener(p -> {
                audio.requestAudioFocus(focusRequest);
                p.start();
                attachVisualizer();
                state(PlaybackState.STATE_PLAYING);
            });
            mp.prepareAsync();
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, t.artist)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, t.album)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, t.duration)
                    .build());
            publishQueue();
            // the cover is decoded away from the main thread and attached when ready
            artPool.execute(() -> {
                Bitmap b = albumArt(t.albumId);
                if (b == null) return;
                mainHandler.post(() -> {
                    if (current != t) return;
                    session.setMetadata(new MediaMetadata.Builder()
                            .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
                            .putString(MediaMetadata.METADATA_KEY_ARTIST, t.artist)
                            .putString(MediaMetadata.METADATA_KEY_ALBUM, t.album)
                            .putLong(MediaMetadata.METADATA_KEY_DURATION, t.duration)
                            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, b)
                            .build());
                });
            });
        } catch (Exception e) {
            android.util.Log.e("Prism", "play failed", e);
        }
    }

    private void onComplete() {
        if (repeatMode == REPEAT_ONE) {
            try {
                mp.seekTo(0);
                mp.start();
            } catch (Exception ignored) { }
        } else if (shuffle && queue.size() > 1) {
            int n;
            do {
                n = (int) (Math.random() * queue.size());
            } while (n == index);
            index = n;
            load();
        } else {
            next();
        }
    }

    private void publishQueue() {
        List<MediaSession.QueueItem> items = new ArrayList<>();
        for (int i = 0; i < queue.size(); i++) {
            Track t = queue.get(i);
            MediaDescription desc = new MediaDescription.Builder()
                    .setTitle(t.title)
                    .setSubtitle(t.artist)
                    .build();
            items.add(new MediaSession.QueueItem(desc, i));
        }
        session.setQueue(items);
        session.setQueueTitle("Моя музыка");
    }

    private void state(int st) {
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM )
                .setState(st, mp.getCurrentPosition(), 1f)
                .build());
        if (onChange != null) onChange.run();
    }

    private Bitmap albumArt(long albumId) {
        InputStream in = null;
        try {
            Uri uri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId);
            in = ctx.getContentResolver().openInputStream(uri);
            return BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            return null;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Exception ignored) { }
        }
    }
}
