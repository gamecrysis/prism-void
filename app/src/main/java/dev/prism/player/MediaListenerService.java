package dev.prism.player;

import android.content.ComponentName;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;

import java.util.List;

/**
 * Reads the phone's media sessions so the player works with any app, not one.
 * Android only shares them through notification access, which the user grants
 * once in the app's settings.
 */
public class MediaListenerService extends NotificationListenerService
        implements MediaSessionManager.OnActiveSessionsChangedListener {

    private static MediaListenerService instance;

    private MediaSessionManager sessions;
    private MediaController controller;

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata metadata) { PrismWidget.updateAll(getApplicationContext()); }
        @Override public void onPlaybackStateChanged(PlaybackState state) { pickSession(); PrismWidget.updateAll(getApplicationContext()); }
        @Override public void onQueueChanged(List<MediaSession.QueueItem> queue) { }
        @Override public void onSessionDestroyed() { pickSession(); }
    };

    @Override
    public void onListenerConnected() {
        instance = this;
        if (!BuildVariant.VOID) VisBridge.keepAlive();
        sessions = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
        try {
            sessions.addOnActiveSessionsChangedListener(this, new ComponentName(this, MediaListenerService.class));
        } catch (SecurityException ignored) {
            // notification access not granted yet
        }
        pickSession();
    }

    @Override
    public void onListenerDisconnected() {
        if (sessions != null) {
            try {
                sessions.removeOnActiveSessionsChangedListener(this);
            } catch (SecurityException ignored) { }
        }
        if (controller != null) controller.unregisterCallback(callback);
        controller = null;
        instance = null;
    }

    @Override
    public void onActiveSessionsChanged(List<MediaController> controllers) {
        pickSession();
        PrismWidget.updateAll(getApplicationContext());
    }

    /** The session that is playing now, else the last one that played. */
    private void pickSession() {
        if (sessions == null) return;
        List<MediaController> list;
        try {
            list = sessions.getActiveSessions(new ComponentName(this, MediaListenerService.class));
        } catch (SecurityException e) {
            return;
        }
        MediaController chosen = null;
        int best = -1;
        for (MediaController c : list) {
            PlaybackState ps = c.getPlaybackState();
            int st = ps == null ? PlaybackState.STATE_NONE : ps.getState();
            int rank = st == PlaybackState.STATE_PLAYING ? 3
                    : (st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING) ? 2
                    : (ps != null && ps.getActions() != 0) ? 1 : 0;
            // a stopped session must not shadow a paused one; keep the current on ties
            if (rank > best || (rank == best && controller != null && c.equals(controller))) {
                best = rank;
                chosen = c;
            }
        }
        if (chosen == controller) return;
        if (controller != null) controller.unregisterCallback(callback);
        controller = chosen;
        if (controller != null) controller.registerCallback(callback);
    }

    public static MediaController current() {
        return instance == null ? null : instance.controller;
    }
}
