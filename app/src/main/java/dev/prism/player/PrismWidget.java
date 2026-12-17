package dev.prism.player;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.widget.RemoteViews;

/** Home-screen widget for any launcher: what plays, from where, and the controls. */
public class PrismWidget extends AppWidgetProvider {

    public static final String ACTION_PREV = "dev.prism.player.widget.PREV";
    public static final String ACTION_TOGGLE = "dev.prism.player.widget.TOGGLE";
    public static final String ACTION_NEXT = "dev.prism.player.widget.NEXT";
    public static final String ACTION_LIKE = "dev.prism.player.widget.LIKE";
    public static final String ACTION_DISLIKE = "dev.prism.player.widget.DISLIKE";

    private static long lastUpdate = 0;

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (action == null) return;
        if (!action.equals(ACTION_PREV) && !action.equals(ACTION_TOGGLE) && !action.equals(ACTION_NEXT)
                && !action.equals(ACTION_LIKE) && !action.equals(ACTION_DISLIKE)) return;
        MediaController c = MediaListenerService.current();
        if (c != null && (action.equals(ACTION_LIKE) || action.equals(ACTION_DISLIKE))) {
            PlaybackState ps = c.getPlaybackState();
            java.util.List<PlaybackState.CustomAction> custom = ps == null ? null : ps.getCustomActions();
            if (custom != null) {
                for (PlaybackState.CustomAction ca : custom) {
                    String n = ca.getName() == null ? "" : ca.getName().toString().toLowerCase();
                    boolean negative = n.contains("не нравится") || n.contains("dislike");
                    boolean positive = !negative && (n.contains("нравится") || n.contains("like"));
                    if ((action.equals(ACTION_LIKE) && positive) || (action.equals(ACTION_DISLIKE) && negative)) {
                        c.getTransportControls().sendCustomAction(ca.getAction(), null);
                        break;
                    }
                }
            }
        }
        if (c != null && !action.equals(ACTION_LIKE) && !action.equals(ACTION_DISLIKE)) {
            PlaybackState ps = c.getPlaybackState();
            if (action.equals(ACTION_TOGGLE)) {
                if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) c.getTransportControls().pause();
                else c.getTransportControls().play();
            } else if (action.equals(ACTION_NEXT)) {
                if (ps != null && (ps.getActions() & PlaybackState.ACTION_SKIP_TO_NEXT) != 0) c.getTransportControls().skipToNext();
            } else {
                if (ps != null && (ps.getActions() & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0) c.getTransportControls().skipToPrevious();
            }
        }
        updateAll(context, true);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        updateAll(context, true);
    }

    public static void updateAll(Context context) {
        updateAll(context, false);
    }

    private static void updateAll(Context context, boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now - lastUpdate < 800) return;
        lastUpdate = now;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName me = new ComponentName(context, PrismWidget.class);
        int[] ids = manager.getAppWidgetIds(me);
        if (ids.length == 0) return;
        manager.updateAppWidget(ids, build(context));
    }

    private static RemoteViews build(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        MediaController c = MediaListenerService.current();

        PendingIntent open = PendingIntent.getActivity(context, 10, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, open);
        views.setOnClickPendingIntent(R.id.prev, command(context, ACTION_PREV, 1));
        views.setOnClickPendingIntent(R.id.toggle, command(context, ACTION_TOGGLE, 2));
        views.setOnClickPendingIntent(R.id.next, command(context, ACTION_NEXT, 3));
        views.setOnClickPendingIntent(R.id.like, command(context, ACTION_LIKE, 4));
        views.setOnClickPendingIntent(R.id.dislike, command(context, ACTION_DISLIKE, 5));

        if (c == null) {
            views.setTextViewText(R.id.title, "Ничего не играет");
            views.setTextViewText(R.id.artist, "Включи музыку в любом приложении");
            views.setTextViewText(R.id.app, "Prism Player");
            views.setImageViewResource(R.id.toggle, android.R.drawable.ic_media_play);
            views.setImageViewResource(R.id.artBack, R.drawable.art_bg);
                return views;
        }

        MediaMetadata md = c.getMetadata();
        PlaybackState ps = c.getPlaybackState();
        String title = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_ARTIST);
        String app = appLabel(context, c.getPackageName());

        views.setTextViewText(R.id.title, title == null || title.isEmpty() ? app : title);
        views.setTextViewText(R.id.artist, artist == null ? "" : artist);
        views.setTextViewText(R.id.app, app);

        boolean liked = false;
        if (ps != null && ps.getCustomActions() != null) {
            for (PlaybackState.CustomAction ca : ps.getCustomActions()) {
                String n = ca.getName() == null ? "" : ca.getName().toString();
                if (n.toLowerCase().contains("нравится") && !n.toLowerCase().contains("не нравится") && n.contains("Выбрано") && !n.contains("Не выбрано")) liked = true;
            }
        }
        views.setImageViewResource(R.id.like, liked ? R.drawable.ic_heart_on : R.drawable.ic_heart);

        Bitmap art = md == null ? null : md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (art == null && md != null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (art != null) {
            views.setImageViewBitmap(R.id.artBack, art);
        } else {
            views.setImageViewResource(R.id.artBack, R.drawable.art_bg);
        }

        boolean playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        views.setImageViewResource(R.id.toggle,
                playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
        return views;
    }

    private static PendingIntent command(Context context, String action, int code) {
        Intent i = new Intent(context, PrismWidget.class).setAction(action);
        return PendingIntent.getBroadcast(context, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static String appLabel(Context context, String pkg) {
        try {
            return context.getPackageManager()
                    .getApplicationLabel(context.getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            if (pkg == null) return "";
            int dot = pkg.lastIndexOf('.');
            String tail = dot >= 0 ? pkg.substring(dot + 1) : pkg;
            return tail.isEmpty() ? pkg : Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
        }
    }
}
