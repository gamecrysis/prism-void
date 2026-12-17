package dev.prism.player;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Keeps our own playback alive in the background, with media controls in the shade. */
public class PrismService extends Service {

    public static final String ACTION_START = "dev.prism.player.START";
    public static final String ACTION_PLAY = "dev.prism.player.PLAY";
    public static final String ACTION_TOGGLE = "dev.prism.player.TOGGLE";
    public static final String ACTION_NEXT = "dev.prism.player.NEXT";
    public static final String ACTION_PREV = "dev.prism.player.PREV";
    public static final String ACTION_CAPTURE = "dev.prism.player.CAPTURE";
    public static final String ACTION_CAPTURE_STOP = "dev.prism.player.CAPTURE_STOP";

    private static final String CHANNEL = "playback";
    private static final int NOTIFICATION = 1;

    private static LocalPlayer player;
    private static List<Track> pendingQueue;
    private static int pendingIndex;
    private boolean foreground = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable widgetTick = new Runnable() {
        @Override public void run() {
            PrismWidget.updateAll(getApplicationContext());
            if (player != null && player.isPlaying()) handler.postDelayed(this, 1000);
        }
    };

    public static LocalPlayer player() {
        return player;
    }

    public static void playQueue(Context ctx, List<Track> queue, int index) {
        pendingQueue = new ArrayList<>(queue);
        pendingIndex = index;
        Intent i = new Intent(ctx, PrismService.class).setAction(ACTION_PLAY);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    public static void command(Context ctx, String action) {
        ctx.startService(new Intent(ctx, PrismService.class).setAction(action));
    }

    /** A running mediaProjection foreground service is required before getMediaProjection(). */
    public static void startCapture(Context ctx) {
        ctx.startService(new Intent(ctx, PrismService.class).setAction(ACTION_CAPTURE));
    }

    public static void stopCapture(Context ctx) {
        ctx.startService(new Intent(ctx, PrismService.class).setAction(ACTION_CAPTURE_STOP));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        player = new LocalPlayer(this);
        player.setOnChange(this::refresh);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Воспроизведение", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (action != null) {
            switch (action) {
                case ACTION_PLAY:
                    if (pendingQueue != null) player.play(pendingQueue, pendingIndex);
                    break;
                case ACTION_TOGGLE:
                    if (player.isPlaying()) player.pause();
                    else player.resume();
                    break;
                case ACTION_NEXT:
                    player.next();
                    break;
                case ACTION_PREV:
                    player.previous();
                    break;
                case ACTION_CAPTURE:
                    // audio capture is only allowed while this service runs with
                    // the mediaProjection type (Android 14+ enforces it)
                    goForeground(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                            | (player.isPlaying()
                                    ? android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK : 0));
                    break;
                case ACTION_CAPTURE_STOP:
                    if (player.current() != null) {
                        goForeground(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                    } else {
                        stopForeground(true);
                        stopSelf();
                    }
                    break;
            }
        }
        if (ACTION_PLAY.equals(action) || ACTION_TOGGLE.equals(action) || ACTION_NEXT.equals(action) || ACTION_PREV.equals(action)) {
            goForeground(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        }
        handler.removeCallbacks(widgetTick);
        if (player != null && player.isPlaying()) handler.postDelayed(widgetTick, 1000);
        return START_NOT_STICKY;
    }

    private void goForeground(int type) {
        startForeground(NOTIFICATION, build(), type);
        foreground = true;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(widgetTick);
        if (player != null) {
            player.release();
            player = null;
        }
        stopForeground(true);
        super.onDestroy();
    }

    private void refresh() {
        if (!foreground) return;
        getSystemService(NotificationManager.class).notify(NOTIFICATION, build());
    }

    private Notification build() {
        Track t = player.current();
        String title = t == null ? "Prism Player" : t.title;
        String sub = t == null ? "" : t.artist;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Action prev = new Notification.Action.Builder(android.R.drawable.ic_media_previous, "Назад", cmd(ACTION_PREV)).build();
        Notification.Action toggle = new Notification.Action.Builder(
                player.isPlaying() ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                "Играть", cmd(ACTION_TOGGLE)).build();
        Notification.Action next = new Notification.Action.Builder(android.R.drawable.ic_media_next, "Вперёд", cmd(ACTION_NEXT)).build();

        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(sub)
                .setContentIntent(open)
                .setOngoing(player.isPlaying())
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(prev)
                .addAction(toggle)
                .addAction(next)
                .setStyle(new Notification.MediaStyle()
                        .setMediaSession(player.session().getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));
        return b.build();
    }

    private PendingIntent cmd(String action) {
        Intent i = new Intent(this, PrismService.class).setAction(action);
        return PendingIntent.getService(this, action.hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
