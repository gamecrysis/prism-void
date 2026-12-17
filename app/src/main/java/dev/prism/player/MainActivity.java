package dev.prism.player;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.ContentUris;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.database.Cursor;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.net.Uri;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private int bg = 0xFF07090F;
    private int card = 0xFF141A26;
    private int ink = 0xFFEDF2FA;
    private int muted = 0xFF8B95A7;
    private int accent = 0xFF3BC9F5;
    private int onAccent = 0xFF0B0F18;
    private boolean darkTheme = true;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private android.media.audiofx.Visualizer globalVis;
    private final FftBands globalBands = new FftBands();
    private long globalVisRetryAt;

    private ImageView backdrop;
    private View veil;
    private android.widget.Space artSpace;
    private SpectrumView spectrum;
    private AudioCapture capture;
    private VisBridge bridge;
    private boolean captureOn = false;
    private boolean bridgeLive = false;
    private TextView captureStatus;
    private Runnable afterRecord;
    private MarqueeText title;
    private TextView artist, appChip, timeNow, timeEnd, accessBtn, pipBtn;
    private TextView banner;
    private GhostView ghost;
    private LinearLayout headRow, columnRoot;
    private TextView tabPlayer, tabLibrary, tabSettings;
    private SeekBar seek;
    private LinearLayout tabsBar;
    private LinearLayout playerPane, libraryPane, settingsPane, actionsRow, libraryList, controlsRow;
    private FlowLayout folderFlow;
    private LinearLayout playerCard, colorCard, spectrumCard, folderCard, sourceCard, aboutCard, browserPane, browserList, haloRow;
    private TextView browserPath;
    private final TextView[] settingsChips = new TextView[5];
    private String settingsTab = "player";
    private TextView symLabel;
    private final TextView[] symChips = new TextView[3];
    private static final String[] ICON_VARIANTS = {"A", "B", "C", "D", "E", "F", "G", "H"};
    private static final int[] ICON_VARIANT_RES = {
            R.mipmap.ic_launcher_a, R.mipmap.ic_launcher_b, R.mipmap.ic_launcher_c,
            R.mipmap.ic_launcher_d, R.mipmap.ic_launcher_e, R.mipmap.ic_launcher_f,
            R.mipmap.ic_launcher_g, R.mipmap.ic_launcher_h};
    private final View[] iconCells = new View[8];
    private final List<View> styleCells = new ArrayList<>();
    private final List<Integer> styleIds = new ArrayList<>();
    private String browseDir = "/storage/emulated/0";
    private final java.util.TreeSet<String> folders = new java.util.TreeSet<>();
    private HeartButton likeBtn, dislikeBtn;
    private TransportButton playBtnT, prevBtn, nextBtn;
    private ModeButton shuffleBtn, repeatBtn;
    private LinearLayout modeRow;
    private ImageView miniArt;
    private final Map<Long, Bitmap> artCache = new HashMap<>();
    private final ExecutorService artPool = Executors.newFixedThreadPool(2);
    private View currentPane;
    private final List<Track> tracks = new ArrayList<>();
    private static final int REQ_AUDIO = 7;
    private static final int REQ_NOTIF = 8;
    private static final int REQ_RECORD = 10;
    private boolean wired = false;
    private boolean inPip = false;
    private long lastSkip = 0;
    private static final String[] PALETTE_NAMES = {"Тема", "Аврора", "Океан", "Неон", "Закат", "Лава", "Лес", "Матрица", "Моно", "Радуга",
            "Янтарь", "Сакура", "Лагуна", "Кобальт", "Мята", "Ультрафиолет", "Медь"};
    private static final int[][] PALETTES = {
            {0xFF1E6F8C, 0xFF3BC9F5, 0xFFCFF6FF},
            {0xFF34D399, 0xFF22D3EE, 0xFFA78BFA},
            {0xFF1D4ED8, 0xFF0EA5E9, 0xFF67E8F9},
            {0xFFF472B6, 0xFFC084FC, 0xFF22D3EE},
            {0xFF7C3AED, 0xFFF97316, 0xFFFDE047},
            {0xFF7F1D1D, 0xFFEF4444, 0xFFFBBF24},
            {0xFF365314, 0xFF84CC16, 0xFFECFCCB},
            {0xFF031A0B, 0xFF16A34A, 0xFF4ADE80},
            {0xFF64748B, 0xFFCBD5E1, 0xFFF8FAFC},
            {0xFF3B82F6, 0xFF22C55E, 0xFFF43F5E},
            {0xFF78350F, 0xFFF59E0B, 0xFFFDE68A},
            {0xFF831843, 0xFFF472B6, 0xFFFBCFE8},
            {0xFF134E4A, 0xFF14B8A6, 0xFF99F6E4},
            {0xFF1E3A8A, 0xFF3B82F6, 0xFFBFDBFE},
            {0xFF064E3B, 0xFF34D399, 0xFFD1FAE5},
            {0xFF4C1D95, 0xFF8B5CF6, 0xFFDDD6FE},
            {0xFF7C2D12, 0xFFFB923C, 0xFFFED7AA},
    };
    private boolean dragging = false;
    private String actionKey = "";

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            // English is applied to the built tree: the strings live in the code
            if ("en".equals(prefs.getString("lang", "ru"))) Localizer.apply(getWindow().getDecorView());
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            start();
        } catch (Throwable e) {
            showCrash(e);
        }
    }

    private void start() {
        prefs = getSharedPreferences("prism", MODE_PRIVATE);
        // a fresh install of the Void test build starts with the baked-in look
        if (prefs.getAll().isEmpty()) DefaultPrefs.apply(prefs);
        settingsTab = prefs.getString("settingsTab", "player");
        applyTheme();
        setTheme(android.R.style.Theme_Material_NoActionBar);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(buildUi());
        capture = new AudioCapture(this, new AudioCapture.Listener() {
            @Override public void onBands(float[] bands) {
                LocalPlayer lp = PrismService.player();
                if (lp == null || !lp.isPlaying() || !lp.visualizerActive()) spectrum.setBands(bands);
            }
            @Override public void onState(boolean on) {
                captureOn = on;
                refreshConnected();
                refreshCaptureStatus();
            }
        });
        bridge = new VisBridge();
        applyVisSettings();
        applyArtScrim();
        updatePipParams();
        goFullscreen();
        askAudio();
        askNotifications();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (title != null) handler.post(tick);
        startBridge();
    }

    /** One VisBridge listener for the activity, restarted whenever the window comes back. */
    private void startBridge() {
        if (bridge == null || BuildVariant.VOID) return; // the Void test app is standalone
        bridge.start(new VisBridge.Listener() {
            @Override public void onBands(float[] bands) {
                if (captureOn) return;
                LocalPlayer lp = PrismService.player();
                if (lp != null && lp.isPlaying() && lp.visualizerActive()) return;
                spectrum.setBands(bands);
            }
            @Override public void onState(boolean connected) {
                bridgeLive = connected;
                refreshConnected();
            }
        });
    }

    /** What feeds the spectrum right now: capture state in the standalone test app. */
    private void refreshCaptureStatus() {
        if (captureStatus == null) return;
        String s;
        if (captureOn) {
            s = "Захват звука: активен";
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            s = "Захват звука: нужно разрешение микрофона";
        } else {
            s = "Захват звука: выключен";
        }
        captureStatus.setText(s);
    }

    /** One source being live is enough to keep animating; both off saves the battery. */
    private void refreshConnected() {
        if (spectrum != null) spectrum.setConnected(captureOn || bridgeLive);
    }

    /**
     * Visualizer on the global mix (session 0): any app's sound with only the
     * microphone permission - no screen-capture consent. Some ROMs mute it
     * (Dolby and friends), so the explicit capture stays as the fallback.
     */
    private void startGlobalVisualizer() {
        if (globalVis != null || System.currentTimeMillis() < globalVisRetryAt) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        try {
            globalVis = new android.media.audiofx.Visualizer(0);
            globalVis.setCaptureSize(android.media.audiofx.Visualizer.getCaptureSizeRange()[1]);
            // same setup as VisBridge, so the picture matches the streamed one
            globalVis.setScalingMode(android.media.audiofx.Visualizer.SCALING_MODE_NORMALIZED);
            globalVis.setMeasurementMode(android.media.audiofx.Visualizer.MEASUREMENT_MODE_NONE);
            globalVis.setDataCaptureListener(new android.media.audiofx.Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(android.media.audiofx.Visualizer v, byte[] wave, int rate) { }
                @Override public void onFftDataCapture(android.media.audiofx.Visualizer v, byte[] fft, int rate) {
                    float[] bands = globalBands.fromFft(fft, rate);
                    if (bands == null) return;
                    handler.post(() -> {
                        if (spectrum != null && !captureOn) {
                            spectrum.setBands(bands);
                            // animate between frames: the data comes at 20-30 Hz
                            spectrum.setConnected(true);
                        }
                    });
                }
            }, Math.min(android.media.audiofx.Visualizer.getMaxCaptureRate(), 30000), false, true);
            globalVis.setEnabled(true);
            android.util.Log.i("Prism", "global visualizer ready");
        } catch (Exception e) {
            android.util.Log.e("Prism", "global visualizer failed", e);
            stopGlobalVisualizer();
            globalVisRetryAt = System.currentTimeMillis() + 5000;
        }
    }

    private void stopGlobalVisualizer() {
        if (globalVis == null) return;
        try {
            globalVis.setEnabled(false);
            globalVis.release();
        } catch (Exception ignored) { }
        globalVis = null;
        refreshConnected();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // in the floating window the screen is paused but still visible: keep it live
        if (inPip) return;
        handler.removeCallbacks(tick);
        stopGlobalVisualizer();
        if (bridge != null) bridge.stop();
        if (capture != null) capture.stop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        stopGlobalVisualizer();
        if (bridge != null) bridge.stop();
        if (capture != null) capture.stop();
        // two threads per activity instance: without this every recreate() leaks them
        artPool.shutdownNow();
    }

    private PendingIntent pipAction(String action, int code) {
        Intent i = new Intent(this, PrismWidget.class).setAction(action);
        return PendingIntent.getBroadcast(this, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PictureInPictureParams pipParams() {
        PictureInPictureParams.Builder params = new PictureInPictureParams.Builder()
                .setAspectRatio(new android.util.Rational(2, 1))
                .setActions(java.util.Arrays.asList(
                        new RemoteAction(Icon.createWithResource(this, android.R.drawable.ic_media_previous), "Назад", "prev", pipAction(PrismWidget.ACTION_PREV, 1)),
                        new RemoteAction(Icon.createWithResource(this, android.R.drawable.ic_media_play), "Играть", "toggle", pipAction(PrismWidget.ACTION_TOGGLE, 2)),
                        new RemoteAction(Icon.createWithResource(this, android.R.drawable.ic_media_next), "Вперёд", "next", pipAction(PrismWidget.ACTION_NEXT, 3))));
        // auto-enter is the switch's job: enabled unconditionally the system enters PiP
        // on every home gesture and the app never gets a chance to prepare the window
        if (Build.VERSION.SDK_INT >= 31) {
            params.setAutoEnterEnabled(prefs.getBoolean("autoPip", false));
        }
        return params.build();
    }

    private void updatePipParams() {
        setPictureInPictureParams(pipParams());
    }

    /** The system asks for PiP (gesture or the switch): prepare the window like the button does. */
    @Override
    public boolean onPictureInPictureRequested() {
        showPane(0);
        inPip = true;
        updatePipParams();
        boolean ok = enterPictureInPictureMode(pipParams());
        if (!ok) inPip = false;
        return ok;
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (inPip || !prefs.getBoolean("autoPip", false)) return;
        try {
            MediaController c = MediaListenerService.current();
            PlaybackState ps = c == null ? null : c.getPlaybackState();
            boolean playing = (ps != null && ps.getState() == PlaybackState.STATE_PLAYING)
                    || (PrismService.player() != null && PrismService.player().isPlaying());
            if (playing) {
                showPane(0);
                inPip = true;
                updatePipParams();
                // if the system refuses (no PiP support), do not stay "in PiP" forever
                if (!enterPictureInPictureMode(pipParams())) inPip = false;
            }
        } catch (Exception ignored) { }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, android.content.res.Configuration config) {
        super.onPictureInPictureModeChanged(inPip, config);
        this.inPip = inPip;
        if (inPip) {
            // the system can enter PiP by itself (auto-enter): do what the manual
            // path does, and restart what onPause may already have stopped
            showPane(0);
            startBridge();
            handler.removeCallbacks(tick);
            handler.post(tick);
        }
        int vis = inPip ? View.GONE : View.VISIBLE;
        if (tabsBar != null) tabsBar.setVisibility(vis);
        if (appChip != null) appChip.setVisibility(vis);
        if (pipBtn != null) pipBtn.setVisibility(vis);
        if (headRow != null) {
            headRow.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            headRow.animate().cancel();
            if (inPip) {
                headRow.setTranslationY(0);
                // the small window: the row is there for orientation, not for reading
                headRow.setAlpha(0.6f);
            } else {
                headRow.setAlpha(1f);
            }
        }
        if (spectrum != null) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) spectrum.getLayoutParams();
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.gravity = Gravity.TOP;
            spectrum.setLayoutParams(lp);
            spectrum.setCenterY(0.5f);
            updateSpectrumInset();
            // small window: the spectrum is the topmost layer, over the text
            if (inPip) spectrum.bringToFront();
            else if (columnRoot != null) columnRoot.bringToFront();
        }
        if (prevBtn != null) prevBtn.setVisibility(vis);
        if (nextBtn != null) nextBtn.setVisibility(vis);
        if (playBtnT != null) playBtnT.setVisibility(vis);
        if (likeBtn != null) likeBtn.setVisibility(vis);
        if (dislikeBtn != null) dislikeBtn.setVisibility(vis);
        if (modeRow != null) modeRow.setVisibility(vis);
        if (actionsRow != null) actionsRow.setVisibility(vis);
        // nothing else in the small window: the row above must not be clipped
        if (seek != null) seek.setVisibility(vis);
        if (timeNow != null) timeNow.setVisibility(vis);
        if (timeEnd != null) timeEnd.setVisibility(vis);
        // and the row itself shrinks with the window
        int artSize = inPip ? dp(28) : dp(46);
        if (miniArt != null) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) miniArt.getLayoutParams();
            lp.width = artSize;
            lp.height = artSize;
            miniArt.setLayoutParams(lp);
        }
        if (title != null) title.setTextSizeSp(inPip ? 14 : 22);
        if (artist != null) artist.setTextSize(inPip ? 10 : 14);
        // back to the full window: the controls panel returns to its own state
        if (!inPip) applyControlsMode();
    }

    private void goFullscreen() {
        try {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } catch (Throwable ignored) { }
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private boolean listenerGranted() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm.isNotificationListenerAccessGranted(new ComponentName(this, MediaListenerService.class));
    }

    private void openListenerSettings() {
        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }

    // ---------------------------------------------------------------- ui

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(bg);

        backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(backdrop, match());

        veil = new View(this);
        root.addView(veil, match());

        spectrum = new SpectrumView(this);
        root.addView(spectrum, match());

        LinearLayout column = new LinearLayout(this);
        columnRoot = column;
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(18), dp(14), dp(18), dp(12));
        root.addView(column, match());

        // ghost of the last gesture action: the only feedback while controls are hidden
        ghost = new GhostView(this);
        ghost.setColor(ink);
        root.addView(ghost, match());

        // top row: source app + access
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        appChip = label("", 12, accent);
        top.addView(appChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pip = glyph("⧉", 18);
        pipBtn = pip;
        pip.setTextColor(muted);
        pip.setOnClickListener(v -> {
            try {
                showPane(0);
                inPip = true;
                updatePipParams();
                if (!enterPictureInPictureMode(pipParams())) inPip = false;
            } catch (Exception ignored) { }
        });
        column.addView(top);

        // panes
        FrameLayout panes = new FrameLayout(this);
        column.addView(panes, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        playerPane = buildPlayer();
        panes.addView(playerPane, match());
        libraryPane = buildLibrary();
        panes.addView(libraryPane, match());
        settingsPane = buildSettings();
        panes.addView(settingsPane, match());

        // tabs
        LinearLayout tabs = new LinearLayout(this);
        tabsBar = tabs;
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(0, dp(8), 0, dp(2));
        tabPlayer = tab("Плеер");
        tabLibrary = tab("Телефон");
        tabSettings = tab("Настройки");
        tabs.addView(tabPlayer, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabs.addView(tabLibrary, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabs.addView(tabSettings, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        column.addView(tabs);

        tabPlayer.setOnClickListener(v -> showPane(0));
        tabLibrary.setOnClickListener(v -> showPane(1));
        tabSettings.setOnClickListener(v -> showPane(2));
        showPane(0);
        return root;
    }

    private boolean controlsShown = true;
    private boolean controlsInit = false;
    private final Runnable hideControlsLater = () -> {
        if (controlsShown && prefs.getBoolean("hideControls", false)) animateControls(false);
    };

    /** With "hide controls" on, only the cover and the track stay; the rest is gestures. */
    private void applyControlsMode() {
        boolean hide = prefs.getBoolean("hideControls", false);
        animateControls(!hide);
    }

    /** Slides the transport/seek/time in or out, and re-arms the idle timer. */
    private void animateControls(boolean show) {
        controlsShown = show;
        View[] views = {controlsRow, seek, timeNow, timeEnd};
        for (View v : views) {
            if (v == null) continue;
            v.animate().cancel();
            if (show) v.setVisibility(View.VISIBLE);
            // INVISIBLE, not GONE: the layout keeps its size, so the title row
            // does not jump when the panel slides away
            v.animate()
                    .translationY(show ? 0 : dp(36))
                    .alpha(show ? 1f : 0f)
                    .setDuration(280)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                    .withEndAction(() -> { if (!controlsShown) v.setVisibility(View.INVISIBLE); })
                    .start();
        }
        // the whole track row travels with the panel (moving it, not its children,
        // so nothing gets clipped), down to just above the tabs when hidden
        float shift = show ? 0 : dp(20);
        if (!show && headRow != null && tabsBar != null && headRow.getHeight() > 0) {
            int[] a = new int[2];
            int[] t = new int[2];
            headRow.getLocationInWindow(a);
            tabsBar.getLocationInWindow(t);
            int baseTop = a[1] - (int) headRow.getTranslationY();
            shift = Math.max(dp(20), t[1] - (baseTop + headRow.getHeight()) - dp(8));
        }
        if (headRow != null) {
            headRow.animate().cancel();
            if (inPip) {
                // the small window always keeps the cover and the track name
                headRow.setTranslationY(0);
            } else {
                headRow.animate()
                        .translationY(shift)
                        .setDuration(280)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                        .start();
            }
        }
        if (spectrum != null) updateSpectrumInset();
        handler.removeCallbacks(hideControlsLater);
        if (show && prefs.getBoolean("hideControls", false)) {
            handler.postDelayed(hideControlsLater, 15000);
        }
    }

    /** A big fading symbol over the screen: the gesture did something. */
    private void flashGhost(int kind) {
        if (ghost != null) ghost.flash(kind);
    }

    /** The spectrum keeps clear of the controls bar - except in PiP, where there is none. */
    private void updateSpectrumInset() {
        if (spectrum == null) return;
        spectrum.setBottomInset(inPip ? 0 : (controlsShown ? dp(170) : 0));
    }

    /** The spectrum palette tints everything; day/night picks light or dark. */
    private void applyTheme() {
        int pi = Math.max(0, Math.min(prefs.getInt("visPalette", 4), PALETTES.length - 1));
        int[] pal = PALETTES[pi];
        if (pi == 0) pal = new int[]{0xFF1E6F8C, 0xFF3BC9F5, 0xFFCFF6FF};
        accent = pal[1];
        onAccent = 0xFF0B0F18;
        String mode = prefs.getString("nightMode", "system");
        boolean dark = mode.equals("dark") || (mode.equals("system")
                && (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES);
        darkTheme = dark;
        if (dark) {
            // quiet neutral surfaces: the palette shows only where it means something
            bg = mix(0xFF0A0C10, pal[0], 0.05f);
            card = mix(0xFF141821, pal[1], 0.04f);
            ink = 0xFFF2F5FA;
            muted = mix(0xFFAAB5C7, pal[1], 0.10f);
        } else {
            bg = mix(0xFFF5F6FA, pal[0], 0.08f);
            card = mix(0xFFFFFFFF, pal[1], 0.07f);
            ink = mix(0xFF10121A, pal[1], 0.15f);
            muted = mix(0xFF5D6B82, pal[1], 0.10f);
        }
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private int mix(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bgc = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bgc - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** No cover: a soft gradient from the current accent instead of a black void. */
    private void applyBackdropFallback() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(accent, 42), withAlpha(bg, 0)});
        backdrop.setImageDrawable(g);
    }

    private void applyArtScrim() {
        if (veil == null) return;
        float s = Math.max(0f, Math.min(1f, prefs.getFloat("artScrim", 0.8f)));
        // one monotonic ramp: 0 = cover fully visible, 1 = cover hidden
        int top = (int) (255 * 0.10f * s);
        int mid = (int) (255 * (0.05f + 0.55f * s));
        int bottom = (int) (255 * (0.05f + 0.90f * s));
        veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(0xFF000000, top), withAlpha(bg, mid), withAlpha(bg, bottom)}));
        if (backdrop != null) {
            boolean show = prefs.getBoolean("showBackdrop", true);
            backdrop.setVisibility(show ? View.VISIBLE : View.GONE);
            backdrop.setAlpha((darkTheme ? 0.22f : 0.30f) * (1f - s));
        }
    }

    /** The same setting reads differently for the ring than for the flat spectra. */
    private void refreshSymLabels() {
        if (symLabel == null || symChips[0] == null) return;
        boolean ring = SpectrumView.isCircular(prefs.getInt("visStyle", 4));
        symLabel.setText(ring ? "Симметрия круга (справа/слева)" : "Симметрия ↔");
        symChips[0].setText("Выкл");
        symChips[1].setText(ring ? "Высокие сверху" : "Высокие в центре");
        symChips[2].setText(ring ? "Басы сверху" : "Басы в центре");
        boolean lr = prefs.getBoolean("visLr", false);
        String lrCenter = prefs.getString("visLrCenter", "high");
        chipLook(symChips[0], !lr);
        chipLook(symChips[1], lr && lrCenter.equals("high"));
        chipLook(symChips[2], lr && lrCenter.equals("low"));
    }

    /** One line at the top of the player page when something essential was not granted. */
    private void updateBanner(boolean listener) {
        if (banner == null) return;
        String msg = null;
        Runnable action = null;
        if (!listener) {
            msg = "Нет доступа к уведомлениям: Prism не видит другие плееры. Включите его в «Настройки → О приложении».";
            action = this::openListenerSettings;
        } else if (checkSelfPermission(audioPermission()) != PackageManager.PERMISSION_GRANTED) {
            msg = "Нет доступа к музыке. Нажмите, чтобы разрешить.";
            action = this::askAudio;
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            msg = "Нет доступа к микрофону: спектр не заработает. Нажмите, чтобы разрешить.";
            action = () -> askRecord(null);
        } else if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            msg = "Нет разрешения на уведомления. Нажмите, чтобы разрешить.";
            action = this::askNotifications;
        }
        if (msg == null) {
            banner.setVisibility(View.GONE);
            return;
        }
        GradientDrawable g = new GradientDrawable();
        g.setColor(withAlpha(accent, darkTheme ? 40 : 55));
        g.setCornerRadius(dp(12));
        banner.setBackground(g);
        banner.setTextColor(darkTheme ? accent : onAccent);
        banner.setText(msg);
        banner.setVisibility(View.VISIBLE);
        final Runnable a = action;
        banner.setOnClickListener(v -> { if (a != null) a.run(); });
    }

    private void applyVisSettings() {
        if (spectrum == null) return;
        spectrum.setStyle(prefs.getInt("visStyle", 4));
        spectrum.setRepeat(prefs.getInt("visRepeat", 1));
        spectrum.setColorMode(prefs.getInt("colorMode", 0));
        spectrum.setHaloMode(prefs.getInt("haloMode", 0));
        spectrum.setHaloTheme(prefs.getInt("haloTheme", 0));
        if (haloRow != null) {
            haloRow.setVisibility(prefs.getInt("visStyle", 4) == SpectrumView.HALO ? View.VISIBLE : View.GONE);
        }
        spectrum.setSymmetry(prefs.getString("visSymmetry", "center"));
        spectrum.setDensity(prefs.getFloat("visDensity", 1f));
        spectrum.setGain(prefs.getFloat("visGain", 1f));
        spectrum.setEq(new float[]{prefs.getFloat("eq0", 1f), prefs.getFloat("eq1", 1f),
                prefs.getFloat("eq2", 1f), prefs.getFloat("eq3", 1f), prefs.getFloat("eq4", 1f)});
        spectrum.setGamma(prefs.getFloat("visGamma", 1f));
        spectrum.setLrMirror(prefs.getBoolean("visLr", false));
        spectrum.setLrCenter(prefs.getString("visLrCenter", "high"));
        int pi = Math.max(0, Math.min(prefs.getInt("visPalette", 4), PALETTES.length - 1));
        int[] pal = PALETTES[pi];
        if (pi == 0) pal = new int[]{mix(accent, 0xFF000000, 0.45f), accent, mix(accent, 0xFFFFFFFF, 0.6f)};
        spectrum.setPalette(pal[0], pal[1], pal[2], PALETTE_NAMES[pi].equals("Радуга"));
        spectrum.setColorTheme(prefs.getInt("colorTheme", 0));
        spectrum.setExtraLayer(prefs.getInt("layerStyle", 4), prefs.getInt("layerPlace", 0),
                prefs.getFloat("layerAlpha", 0.5f));
        spectrum.setReflections(prefs.getInt("reflMode", 0), prefs.getInt("reflWhere", 0),
                prefs.getInt("reflCount", 1), prefs.getFloat("reflAlpha", 0.35f));
        spectrum.setExtraReflections(prefs.getInt("layerReflMode", 0), prefs.getInt("layerReflCount", 1), 0.35f);
        spectrum.setExtraTone(prefs.getFloat("layerBright", 1f), prefs.getFloat("layerSat", 1f));
    }

    private void showPane(int which) {
        playerPane.setVisibility(which == 0 ? View.VISIBLE : View.GONE);
        libraryPane.setVisibility(which == 1 ? View.VISIBLE : View.GONE);
        settingsPane.setVisibility(which == 2 ? View.VISIBLE : View.GONE);
        if (which != 2) hideBrowser();
        View pane = which == 0 ? playerPane : which == 1 ? libraryPane : settingsPane;
        if (pane != currentPane) {
            pane.setAlpha(0f);
            pane.animate().alpha(1f).setDuration(160).start();
            currentPane = pane;
        }
        tabLook(tabPlayer, which == 0);
        tabLook(tabLibrary, which == 1);
        tabLook(tabSettings, which == 2);
    }

    private void tabLook(TextView t, boolean on) {
        if (!on) {
            t.setTextColor(muted);
            t.setBackground(null);
            return;
        }
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(16));
        if (darkTheme) {
            pill.setColor(withAlpha(accent, 46));
            t.setTextColor(accent);
        } else {
            pill.setColor(accent);
            t.setTextColor(onAccent);
        }
        t.setBackground(pill);
    }

    private LinearLayout buildPlayer() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(0, dp(16), 0, 0);

        // one line at the top when an essential permission is missing
        banner = label("", 11.5f, onAccent);
        banner.setPadding(dp(14), dp(10), dp(14), dp(10));
        banner.setVisibility(View.GONE);
        p.addView(banner);

        // the flexible space keeps the track row and controls at the bottom of the pane
        artSpace = new android.widget.Space(this);
        p.addView(artSpace, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout head = new LinearLayout(this);
        headRow = head;
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headLp.topMargin = dp(14);

        miniArt = new ImageView(this);
        miniArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable miniBg = new GradientDrawable();
        miniBg.setColor(card);
        miniBg.setCornerRadius(dp(10));
        miniArt.setBackground(miniBg);
        miniArt.setClipToOutline(true);
        head.addView(miniArt, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, 0, 0);
        title = new MarqueeText(this);
        title.setTextSizeSp(22);
        title.setTextColor(ink);
        texts.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(30)));
        artist = label("", 14, muted);
        artist.setSingleLine(true);
        artist.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(artist);
        head.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // the PiP button sits next to the cover and the track name
        head.addView(pipBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));
        p.addView(head, headLp);

        seek = new SeekBar(this);
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(accent);
        thumb.setSize(dp(16), dp(16));
        seek.setThumb(thumb);
        seek.setThumbOffset(dp(8));
        seek.setPadding(dp(2), 0, dp(2), 0);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser) timeNow.setText(clock(value));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                MediaController c = MediaListenerService.current();
                if (c != null) c.getTransportControls().seekTo(bar.getProgress());
            }
        });
        p.addView(seek, marginTop(dp(6)));

        LinearLayout times = new LinearLayout(this);
        timeNow = label("0:00", 11, muted);
        timeEnd = label("0:00", 11, muted);
        timeEnd.setGravity(Gravity.END);
        times.addView(timeNow, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        times.addView(timeEnd, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        p.addView(times);

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(0, dp(4), 0, 0);
        prevBtn = new TransportButton(this, TransportButton.PREV);
        prevBtn.setColors(ink, accent, onAccent);
        playBtnT = new TransportButton(this, TransportButton.TOGGLE);
        playBtnT.setColors(ink, accent, onAccent);
        nextBtn = new TransportButton(this, TransportButton.NEXT);
        nextBtn.setColors(ink, accent, onAccent);
        likeBtn = new HeartButton(this, HeartButton.LIKE);
        likeBtn.setColors(muted, 0xFFF43F5E, bg);
        dislikeBtn = new HeartButton(this, HeartButton.DISLIKE);
        dislikeBtn.setColors(muted, 0xFFF43F5E, bg);
        prevBtn.setOnClickListener(v -> {
            MediaController c = MediaListenerService.current();
            if (c != null) skip(c, false);
        });
        playBtnT.setOnClickListener(v -> {
            MediaController c = MediaListenerService.current();
            if (c == null) return;
            PlaybackState ps = c.getPlaybackState();
            if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) c.getTransportControls().pause();
            else c.getTransportControls().play();
        });
        nextBtn.setOnClickListener(v -> {
            MediaController c = MediaListenerService.current();
            if (c != null) skip(c, true);
        });
        controls.addView(dislikeBtn, new LinearLayout.LayoutParams(0, dp(60), 1f));
        controls.addView(prevBtn, new LinearLayout.LayoutParams(dp(64), dp(60)));
        controls.addView(playBtnT, new LinearLayout.LayoutParams(dp(72), dp(72)));
        controls.addView(nextBtn, new LinearLayout.LayoutParams(dp(64), dp(60)));
        controls.addView(likeBtn, new LinearLayout.LayoutParams(0, dp(60), 1f));
        controlsRow = controls;
        p.addView(controls);

        GestureDetector fling = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (Math.abs(vy) > Math.abs(vx) && Math.abs(vy) > 300) {
                    // swipe up pulls the controls out, swipe down tucks them away
                    animateControls(vy < 0);
                    return true;
                }
                if (Math.abs(vx) < Math.abs(vy) || Math.abs(vx) < 300) return false;
                MediaController c = MediaListenerService.current();
                if (c == null) return false;
                skip(c, vx < 0);
                flashGhost(vx < 0 ? GhostView.NEXT : GhostView.PREV);
                return true;
            }
            // one tap plays/pauses, two taps like - the gestures stay live with the
            // controls open, so there is always feedback
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (playBtnT != null) {
                    flashGhost(playBtnT.isPlaying() ? GhostView.PAUSE : GhostView.PLAY);
                    playBtnT.performClick();
                }
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (likeBtn != null && likeBtn.getVisibility() == View.VISIBLE) {
                    flashGhost(GhostView.LIKE);
                    likeBtn.performClick();
                }
                return true;
            }
        });
        p.setOnTouchListener((v, e) -> {
            fling.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && controlsShown
                    && prefs.getBoolean("hideControls", false)) {
                handler.removeCallbacks(hideControlsLater);
                handler.postDelayed(hideControlsLater, 15000);
            }
            // claim the stream so the detector keeps getting moves after the down
            return true;
        });

        modeRow = new LinearLayout(this);
        modeRow.setGravity(Gravity.CENTER);
        shuffleBtn = new ModeButton(this, ModeButton.SHUFFLE);
        shuffleBtn.setColors(muted, accent);
        repeatBtn = new ModeButton(this, ModeButton.REPEAT);
        repeatBtn.setColors(muted, accent);
        modeRow.addView(shuffleBtn, new LinearLayout.LayoutParams(dp(56), dp(38)));
        modeRow.addView(repeatBtn, new LinearLayout.LayoutParams(dp(56), dp(38)));
        modeRow.setVisibility(View.GONE);
        p.addView(modeRow);

        actionsRow = new LinearLayout(this);
        actionsRow.setPadding(0, dp(2), 0, 0);
        p.addView(actionsRow);
        return p;
    }

    private LinearLayout buildLibrary() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, 0);
        ScrollView scroll = new ScrollView(this);
        libraryList = new LinearLayout(this);
        libraryList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(libraryList);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return box;
    }

    private String audioPermission() {
        return Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == AudioCapture.REQUEST && capture != null) capture.onResult(resultCode, data);
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    private void wirePlayer() {
        if (wired) return;
        LocalPlayer lp = PrismService.player();
        if (lp == null) return;
        wired = true;
        lp.setSpectrumListener(bands -> handler.post(() -> {
            if (spectrum != null) {
                spectrum.setBands(bands);
                spectrum.setConnected(true);
            }
        }));
    }

    private void askAudio() {
        if (checkSelfPermission(audioPermission()) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{audioPermission()}, REQ_AUDIO);
        } else {
            loadLibrary();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == REQ_AUDIO) loadLibrary();
        if (code == REQ_RECORD) {
            Runnable next = afterRecord;
            afterRecord = null;
            if (next != null && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) next.run();
            refreshCaptureStatus();
        }
    }

    /** Asks for the microphone access the spectrum sources need, then runs the action. */
    private void askRecord(Runnable then) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            if (then != null) then.run();
            return;
        }
        afterRecord = then;
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD);
    }

    private java.util.Set<String> chosenFolders() {
        return prefs.getStringSet("foldersOn", java.util.Collections.emptySet());
    }

    private boolean anyPrefix(java.util.Set<String> chosen, String path) {
        for (String c : chosen) {
            if (c.startsWith("/") && path.startsWith(c)) return true;
        }
        return false;
    }

    private void refreshFolderChips() {
        if (folderFlow == null) return;
        folderFlow.removeAllViews();
        java.util.Set<String> chosen = chosenFolders();
        java.util.TreeSet<String> shown = new java.util.TreeSet<>(folders);
        for (String c : chosen) {
            if (c.startsWith("/")) shown.add(c);
        }
        if (shown.isEmpty()) {
            folderFlow.addView(label("Все папки", 11, muted));
            return;
        }
        for (String f : shown) {
            boolean on = chosen.isEmpty() || chosen.contains(f);
            String caption = f.startsWith("/") ? new java.io.File(f).getName() : f;
            if (caption.isEmpty()) caption = f;
            TextView chipView = chip(caption);
            chipView.setTextColor(on ? ink : muted);
            chipView.setOnClickListener(v -> toggleFolder(f));
            folderFlow.addView(chipView, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void toggleFolder(String f) {
        java.util.Set<String> next = new java.util.HashSet<>(chosenFolders());
        if (next.isEmpty()) {
            next.addAll(folders);
            next.remove(f);
        } else if (!next.remove(f)) {
            next.add(f);
        }
        if (!next.isEmpty() && next.containsAll(folders) && next.size() == folders.size()) next.clear();
        prefs.edit().putStringSet("foldersOn", next).apply();
        loadLibrary();
    }

    private void loadArt(ImageView view, long albumId) {
        Bitmap cached = artCache.get(albumId);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setTag(albumId);
        artPool.execute(() -> {
            Bitmap b = albumArt(albumId);
            handler.post(() -> {
                if (b != null) artCache.put(albumId, b);
                Object tag = view.getTag();
                if (tag instanceof Long && (Long) tag == albumId) view.setImageBitmap(b);
            });
        });
    }

    private Bitmap albumArt(long albumId) {
        InputStream in = null;
        try {
            Uri uri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            in = getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            in.close();
            int sample = 1;
            int size = dp(44);
            while (o.outWidth / sample > size * 2) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            in = getContentResolver().openInputStream(uri);
            return BitmapFactory.decodeStream(in, null, o);
        } catch (Exception e) {
            return null;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Exception ignored) { }
        }
    }

    private void loadLibrary() {
        if (libraryList == null) return;
        libraryList.removeAllViews();
        tracks.clear();
        folders.clear();
        if (checkSelfPermission(audioPermission()) != PackageManager.PERMISSION_GRANTED) {
            TextView ask = label("Нет доступа к музыке - нажми, чтобы разрешить", 13, 0xFFF5B45B);
            ask.setPadding(0, dp(10), 0, dp(10));
            ask.setOnClickListener(v -> askAudio());
            libraryList.addView(ask);
            return;
        }
        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0"
                + " AND " + MediaStore.Audio.Media.IS_RINGTONE + " = 0"
                + " AND " + MediaStore.Audio.Media.IS_NOTIFICATION + " = 0"
                + " AND " + MediaStore.Audio.Media.IS_ALARM + " = 0";
        java.util.Set<String> chosen = chosenFolders();
        try (Cursor c = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
                        MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID,
                        MediaStore.Audio.Media.DATA, MediaStore.MediaColumns.RELATIVE_PATH},
                selection, null, MediaStore.Audio.Media.TITLE + " ASC")) {
            while (c != null && c.moveToNext()) {
                String path = c.getString(6) == null ? "" : c.getString(6).toLowerCase();
                String artistName = c.getString(2) == null ? "" : c.getString(2);
                long length = c.getLong(4);
                String ext = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : "";
                boolean messengerDir = path.contains("/mysocket/") || path.contains("/kassandra/")
                        || path.contains("/telegram/") || path.contains("whatsapp")
                        || path.contains("/voice") || path.contains("/recordings/") || path.contains("/call");
                boolean unknownArtist = artistName.isEmpty() || artistName.equalsIgnoreCase("<unknown>");
                boolean voiceExt = ext.equals("wav") || ext.equals("opus") || ext.equals("amr") || ext.equals("3gp");
                if (messengerDir || length < 10000 || (unknownArtist && voiceExt)) continue;
                String rel = c.getString(7) == null ? "" : c.getString(7);
                String top = rel.isEmpty() ? "Корень" : rel.split("/")[0];
                folders.add(top);
                if (!chosen.isEmpty() && !chosen.contains(top) && !anyPrefix(chosen, path)) continue;
                tracks.add(new Track(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4), c.getLong(5)));
            }
        } catch (Exception e) {
            android.util.Log.e("Prism", "library failed", e);
        }
        refreshFolderChips();
        if (tracks.isEmpty()) {
            libraryList.addView(label("Музыки на телефоне не найдено", 13, muted));
            return;
        }
        TextView countLabel = label(tracks.size() + " треков", 11, muted);
        countLabel.setPadding(0, 0, 0, dp(6));
        libraryList.addView(countLabel);
        for (int i = 0; i < tracks.size(); i++) {
            Track t = tracks.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));
            row.setMinimumHeight(dp(64));
            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable coverBg = new GradientDrawable();
            coverBg.setColor(card);
            coverBg.setCornerRadius(dp(8));
            cover.setBackground(coverBg);
            cover.setClipToOutline(true);
            row.addView(cover, new LinearLayout.LayoutParams(dp(44), dp(44)));
            loadArt(cover, t.albumId);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, 0, 0);
            TextView name = label(t.title, 14, ink);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            TextView sub = label(t.artist + (t.album.isEmpty() ? "" : " · " + t.album), 11, muted);
            sub.setSingleLine(true);
            texts.addView(name);
            texts.addView(sub);
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final int idx = i;
            row.setOnClickListener(v -> {
                // the Visualizer needs the microphone permission too; ask now, play anyway
                askRecord(null);
                PrismService.playQueue(this, tracks, idx);
                showPane(0);
            });
            libraryList.addView(row);
            View divider = new View(this);
            divider.setBackgroundColor(withAlpha(ink, 20));
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.5f)));
            divLp.leftMargin = dp(56);
            libraryList.addView(divider, divLp);
        }
    }

    private LinearLayout buildSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, 0);

        FlowLayout tabRow = new FlowLayout(this, dp(8));
        String[] names = {"Плеер", "Темы", "Спектр", "Папки", "О приложении"};
        String[] keys = {"player", "color", "spectrum", "folders", "about"};
        for (int i = 0; i < names.length; i++) {
            final String key = keys[i];
            TextView chipView = chip(names[i]);
            chipView.setGravity(Gravity.CENTER);
            chipView.setOnClickListener(v -> {
                settingsTab = key;
                prefs.edit().putString("settingsTab", key).apply();
                hideBrowser();
                applySettingsTab();
            });
            settingsChips[i] = chipView;
            tabRow.addView(chipView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        box.addView(tabRow);

        FrameLayout content = new FrameLayout(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, 0);
        scroll.addView(list);
        content.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        playerCard = card(list, "Плеер");

        playerCard.addView(toggleRow("showApp", "Показывать приложение", true));
        playerCard.addView(toggleRow("showActions", "Кнопки плеера-источника", true));
        playerCard.addView(toggleRow("autoPip", "Авто-вход в PiP", false));
        playerCard.addView(toggleRow("hideControls", "Скрывать управление", false));

        colorCard = card(list, "Темы");
        colorCard.addView(sectionLabel("День/ночь"));
        colorCard.addView(chipRowStr(new String[][]{{"system", "Система"}, {"dark", "Тёмная"}, {"light", "Светлая"}},
                "nightMode", "system", v -> recreate()));
        colorCard.addView(sectionLabel("Цветовая тема"));
        colorCard.addView(chipRowInt(new String[][]{
                {"0", "Стандарт"}, {"1", "Радуга"}, {"2", "Holo"}, {"3", "Моно"},
                {"4", "Неон"}, {"5", "Иридисцент"}}, "colorTheme", 0, v -> applyVisSettings()));
        colorCard.addView(sectionLabel("Распределение цвета"));
        colorCard.addView(chipRow(new String[][]{
                {"0", "По частоте"}, {"1", "Один цвет"}, {"2", "По позиции"}, {"4", "Инверсия"}}, v -> {
            prefs.edit().putInt("colorMode", Integer.parseInt(v)).apply();
            applyVisSettings();
        }));
        colorCard.addView(sectionLabel("Палитра"));
        FlowLayout palFlow = new FlowLayout(this, dp(8));
        for (int i = 0; i < PALETTE_NAMES.length; i++) {
            final int idx = i;
            int[] pal = PALETTES[i];
            TextView chipView = label(PALETTE_NAMES[i], 12, 0xFF0B0F18);
            chipView.setPadding(dp(14), dp(11), dp(14), dp(11));
            chipView.setMinHeight(dp(46));
            chipView.setGravity(Gravity.CENTER);
            GradientDrawable swatch = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{pal[0], pal[1], pal[2]});
            swatch.setCornerRadius(dp(14));
            if (i == prefs.getInt("visPalette", 4)) swatch.setStroke(dp(2), 0xFFFFFFFF);
            chipView.setBackground(swatch);
            chipView.setOnClickListener(v -> {
                prefs.edit().putInt("visPalette", idx).apply();
                recreate();
            });
            palFlow.addView(chipView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        colorCard.addView(palFlow);
        colorCard.addView(slider("artScrim", "Затемнение обложки", 0f, 1f, 0.8f));
        colorCard.addView(toggleRow("showBackdrop", "Обложка на фоне", true));

        spectrumCard = card(list, "Спектр");
        spectrumCard.addView(sectionLabel("Вид"));
        FlowLayout styleFlow = new FlowLayout(this, dp(6));
        String[][] styles = {{"0", "Полосы"}, {"1", "Волна"}, {"2", "Лента"}, {"3", "Точки"},
                {"4", "Кольцо"}, {"5", "Площадь"}, {"6", "Линии"},
                {"8", "Кольцо ×2"}, {"9", "Геометрия"}, {"10", "Точки-волна"},
                {"11", "Орбита"}, {"12", "Меридиан"}, {"13", "Жидкость"}, {"14", "Halo"}};
        for (String[] opt : styles) {
            styleFlow.addView(styleOption(opt[0], opt[1]),
                    new ViewGroup.LayoutParams(dp(72), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        spectrumCard.addView(styleFlow);
        refreshStyleCells(prefs.getInt("visStyle", 4));
        haloRow = new LinearLayout(this);
        haloRow.setOrientation(LinearLayout.VERTICAL);
        haloRow.addView(sectionLabel("Halo: круг"));
        haloRow.addView(chipRowInt(new String[][]{{"0", "Пики"}, {"1", "Волна"}, {"2", "Линии"}},
                "haloMode", 0, v -> applyVisSettings()));
        haloRow.addView(sectionLabel("Halo: цвет"));
        haloRow.addView(chipRowInt(new String[][]{{"0", "Тема"}, {"1", "Радуга"}},
                "haloTheme", 0, v -> applyVisSettings()));
        haloRow.setVisibility(prefs.getInt("visStyle", 4) == SpectrumView.HALO ? View.VISIBLE : View.GONE);
        spectrumCard.addView(haloRow);
        LinearLayout layerBox = collapsible(spectrumCard, "Дополнительный слой", false);
        layerBox.addView(chipRowInt(new String[][]{
                {"0", "Выкл"}, {"1", "Фон"}, {"2", "Перед"}, {"3", "Внутри"}, {"4", "Снаружи"}},
                "layerPlace", 0, v -> applyVisSettings()));
        FlowLayout layerStyles = new FlowLayout(this, dp(6));
        for (String[] opt : styles) {
            TextView layerChip = chip(opt[1]);
            layerChip.setOnClickListener(x -> {
                prefs.edit().putInt("layerStyle", Integer.parseInt(opt[0])).apply();
                applyVisSettings();
            });
            layerStyles.addView(layerChip, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        layerBox.addView(layerStyles);
        layerBox.addView(slider("layerAlpha", "Прозрачность слоя", 0.1f, 1f, 0.5f));
        layerBox.addView(slider("layerBright", "Яркость слоя", 0.3f, 1.6f, 1f));
        layerBox.addView(slider("layerSat", "Насыщенность слоя", 0f, 2f, 1f));
        layerBox.addView(chipRowInt(new String[][]{
                {"0", "Слой: без отражений"}, {"1", "Слой: горизонт"}, {"2", "Слой: вертикаль"}},
                "layerReflMode", 0, v -> applyVisSettings()));
        layerBox.addView(chipRowInt(new String[][]{{"1", "Слой ×1"}, {"2", "Слой ×2"}, {"3", "Слой ×3"}},
                "layerReflCount", 1, v -> applyVisSettings()));
        LinearLayout reflBox = collapsible(spectrumCard, "Отражения", false);
        reflBox.addView(chipRowInt(new String[][]{
                {"0", "Выкл"}, {"1", "Горизонт"}, {"2", "Вертикаль"}, {"3", "Двойное"}, {"4", "Радиальное"}},
                "reflMode", 0, v -> applyVisSettings()));
        reflBox.addView(chipRowInt(new String[][]{
                {"0", "Тот же размер"}, {"1", "Внутрь"}, {"2", "Наружу"}},
                "reflWhere", 0, v -> applyVisSettings()));
        reflBox.addView(chipRowInt(new String[][]{{"1", "×1"}, {"2", "×2"}, {"3", "×3"}},
                "reflCount", 1, v -> applyVisSettings()));
        reflBox.addView(slider("reflAlpha", "Яркость отражений", 0.1f, 0.8f, 0.35f));
        spectrumCard.addView(slider("visDensity", "Плотность", 0.5f, 1.8f, 1f));
        spectrumCard.addView(slider("visGain", "Чувствительность", 0.5f, 3f, 1f));
        LinearLayout eqBox = collapsible(spectrumCard, "Эквалайзер", false);
        eqBox.addView(slider("eq0", "НЧ", 0.5f, 2f, 1f));
        eqBox.addView(slider("eq1", "НСЧ", 0.5f, 2f, 1f));
        eqBox.addView(slider("eq2", "СЧ", 0.5f, 2f, 1f));
        eqBox.addView(slider("eq3", "СВЧ", 0.5f, 2f, 1f));
        eqBox.addView(slider("eq4", "ВЧ", 0.5f, 2f, 1f));
        spectrumCard.addView(slider("visGamma", "Кривая", 0.5f, 1.5f, 1f));
        LinearLayout symBox = collapsible(spectrumCard, "Симметрия", true);
        symLabel = sectionLabel("Симметрия ↔");
        symBox.addView(symLabel);
        FlowLayout symFlow = new FlowLayout(this, dp(8));
        String[] symCodes = {"off", "high", "low"};
        for (int i = 0; i < symCodes.length; i++) {
            final String code = symCodes[i];
            TextView chipView = chip("");
            symChips[i] = chipView;
            chipView.setOnClickListener(v -> {
                prefs.edit().putBoolean("visLr", !code.equals("off")).apply();
                if (!code.equals("off")) prefs.edit().putString("visLrCenter", code).apply();
                applyVisSettings();
            });
            symFlow.addView(chipView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        symBox.addView(symFlow);
        refreshSymLabels();
        symBox.addView(sectionLabel("Разделение вверх/вниз"));
        symBox.addView(chipRowStr(new String[][]{
                {"off", "Выкл"}, {"center", "Центр"}, {"bottom", "Низ"}},
                "visSymmetry", "center", v -> applyVisSettings()));
        symBox.addView(sectionLabel("Повтор по кругу"));
        symBox.addView(chipRowInt(new String[][]{{"1", "×1"}, {"2", "×2"}, {"3", "×3"}, {"4", "×4"}},
                "visRepeat", 1, v -> applyVisSettings()));
        LinearLayout presetBox = collapsible(spectrumCard, "Пресеты", false);
        FlowLayout presetFlow = new FlowLayout(this, dp(8));
        for (int i = 1; i <= 4; i++) {
            final int slot = i;
            TextView pv = chip("Пресет " + i);
            pv.setOnClickListener(v -> loadPreset(slot));
            pv.setOnLongClickListener(v -> {
                savePreset(slot);
                android.widget.Toast.makeText(this, "Сохранён пресет " + slot,
                        android.widget.Toast.LENGTH_SHORT).show();
                return true;
            });
            presetFlow.addView(pv, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        presetBox.addView(presetFlow);
        presetBox.addView(label("Тап - применить, долгое нажатие - сохранить текущий вид.", 11, muted));

        folderCard = card(list, "Папки с музыкой");
        folderFlow = new FlowLayout(this, dp(8));
        folderCard.addView(folderFlow);
        TextView addFolder = chip("＋ Добавить папку");
        addFolder.setOnClickListener(v -> showBrowser("/storage/emulated/0"));
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.topMargin = dp(8);
        folderCard.addView(addFolder, addLp);
        folderCard.addView(label("Пусто - показывать все папки. Тап по папке включает/выключает её.", 11, muted));

        aboutCard = card(list, "О приложении");
        LinearLayout logoRow = new LinearLayout(this);
        logoRow.setOrientation(LinearLayout.HORIZONTAL);
        logoRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView rune = new ImageView(this);
        rune.setImageResource(R.drawable.ic_rune);
        logoRow.addView(rune, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView wordmark = label("PRISM", 20, ink);
        wordmark.setLetterSpacing(0.3f);
        LinearLayout.LayoutParams wordLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wordLp.leftMargin = dp(10);
        logoRow.addView(wordmark, wordLp);
        aboutCard.addView(logoRow);
        aboutCard.addView(label("Prism Player", 12, muted));
        String version;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            version = "?";
        }
        aboutCard.addView(label("Версия " + version, 12, muted));
        aboutCard.addView(label("Плеер-центр: управляет музыкой любого приложения через медиа-сессии Android, играет локальные файлы и рисует живой спектр.", 12, muted));
        accessBtn = chip("");
        accessBtn.setOnClickListener(v -> openListenerSettings());
        LinearLayout.LayoutParams accLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        accLp.topMargin = dp(8);
        aboutCard.addView(accessBtn, accLp);

        // one button with the flag of the current language: a tap switches it
        boolean english = "en".equals(prefs.getString("lang", "ru"));
        TextView langBtn = chip(english ? "🇬🇧 English" : "🇷🇺 Русский");
        langBtn.setOnClickListener(v -> {
            prefs.edit().putString("lang", english ? "ru" : "en").apply();
            // rebuild from scratch: English is applied on top of the tree, so going
            // back to Russian needs fresh views
            recreate();
        });
        LinearLayout.LayoutParams langLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        langLp.topMargin = dp(6);
        aboutCard.addView(langBtn, langLp);

        aboutCard.addView(sectionLabel("Иконка приложения"));
        FlowLayout iconRow = new FlowLayout(this, dp(8));
        for (int i = 0; i < ICON_VARIANTS.length; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(6), dp(8), dp(6), dp(8));
            ImageView preview = new ImageView(this);
            preview.setImageResource(ICON_VARIANT_RES[i]);
            cell.addView(preview, new LinearLayout.LayoutParams(dp(52), dp(52)));
            TextView name = label(ICON_VARIANTS[i], 10, muted);
            name.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nameLp.topMargin = dp(4);
            cell.addView(name, nameLp);
            cell.setOnClickListener(v -> {
                setIconVariant(idx);
                refreshIconCells();
            });
            iconRow.addView(cell, new ViewGroup.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            iconCells[i] = cell;
        }
        aboutCard.addView(iconRow);
        aboutCard.addView(label("Иконка на рабочем столе сменится через пару секунд.", 11, muted));
        refreshIconCells();

        sourceCard = card(list, "Источник звука");
        TextView captureBtn = chip("Включить захват звука (для любого плеера)");
        captureBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        captureBtn.setOnClickListener(v -> askRecord(() -> { if (capture != null) capture.request(); }));
        sourceCard.addView(captureBtn);
        captureStatus = label("", 11, muted);
        captureStatus.setPadding(0, dp(8), 0, 0);
        sourceCard.addView(captureStatus);
        refreshCaptureStatus();

        browserPane = buildBrowser();
        content.addView(browserPane, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        browserPane.setVisibility(View.GONE);

        box.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        applySettingsTab();
        return box;
    }

    private void applySettingsTab() {
        String[] keys = {"player", "color", "spectrum", "folders", "about"};
        LinearLayout[] cards = {playerCard, colorCard, spectrumCard, folderCard, aboutCard};
        for (int i = 0; i < keys.length; i++) {
            boolean on = keys[i].equals(settingsTab);
            if (cards[i] != null) cards[i].setVisibility(on ? View.VISIBLE : View.GONE);
            if (settingsChips[i] != null) chipLook(settingsChips[i], on);
        }
        if (sourceCard != null) sourceCard.setVisibility(settingsTab.equals("folders") ? View.VISIBLE : View.GONE);
    }

    private void chipLook(TextView t, boolean on) {
        t.setTextColor(on ? onAccent : ink);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor(on ? accent : card);
        if (!on) g.setStroke(1, withAlpha(ink, 18));
        t.setBackground(g);
    }

    /**
     * The launcher aliases live under the application id, but a test build can
     * keep the code package in the manifest: fall back to it when the first
     * component does not exist (a missing one throws and kills the app).
     */
    private ComponentName iconComponent(String variant) {
        PackageManager pm = getPackageManager();
        String app = getPackageName();
        ComponentName cn = new ComponentName(app, app + ".Icon" + variant);
        try {
            pm.getActivityInfo(cn, 0);
            return cn;
        } catch (PackageManager.NameNotFoundException e) {
            return new ComponentName(app, getClass().getPackage().getName() + ".Icon" + variant);
        }
    }

    private void setIconVariant(int idx) {
        PackageManager pm = getPackageManager();
        for (int i = 0; i < ICON_VARIANTS.length; i++) {
            ComponentName cn = iconComponent(ICON_VARIANTS[i]);
            pm.setComponentEnabledSetting(cn,
                    i == idx ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                             : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
        }
        prefs.edit().putInt("iconVariant", idx).apply();
    }

    private void refreshIconCells() {
        int active = prefs.getInt("iconVariant", 0);
        for (int i = 0; i < iconCells.length; i++) {
            View cell = iconCells[i];
            if (cell == null) continue;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(14));
            if (i == active) {
                g.setColor(withAlpha(accent, 38));
                g.setStroke(2, accent);
            } else {
                g.setColor(Color.TRANSPARENT);
                g.setStroke(1, withAlpha(ink, 18));
            }
            cell.setBackground(g);
        }
    }

    private static final String[] PRESET_KEYS = {"visStyle", "colorTheme", "visPalette", "layerPlace",
            "layerStyle", "layerAlpha", "layerBright", "layerSat", "layerReflMode", "layerReflCount",
            "reflMode", "reflWhere", "reflCount", "reflAlpha", "visSymmetry", "visLr", "visLrCenter",
            "visDensity", "visGain", "visGamma", "eq0", "eq1", "eq2", "eq3", "eq4", "haloMode", "haloTheme", "visRepeat", "colorMode"};

    /** Saves the current look into a slot; missing values clear the slot's entry. */
    private void savePreset(int slot) {
        SharedPreferences.Editor e = prefs.edit();
        for (String k : PRESET_KEYS) {
            String pk = "preset" + slot + "_" + k;
            Object v = prefs.getAll().get(k);
            if (v instanceof Integer) e.putInt(pk, (Integer) v);
            else if (v instanceof Boolean) e.putBoolean(pk, (Boolean) v);
            else if (v instanceof Float) e.putFloat(pk, (Float) v);
            else if (v instanceof String) e.putString(pk, (String) v);
            else e.remove(pk);
        }
        e.apply();
    }

    /** Applies a slot; keys that were never saved fall back to their defaults. */
    private void loadPreset(int slot) {
        SharedPreferences.Editor e = prefs.edit();
        for (String k : PRESET_KEYS) {
            Object v = prefs.getAll().get("preset" + slot + "_" + k);
            if (v instanceof Integer) e.putInt(k, (Integer) v);
            else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
            else if (v instanceof Float) e.putFloat(k, (Float) v);
            else if (v instanceof String) e.putString(k, (String) v);
            else e.remove(k);
        }
        e.apply();
        recreate();
    }

    /** A live mini-preview of one spectrum style, with its name under it. */
    private View styleOption(String id, String name) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(dp(2), dp(4), dp(2), dp(4));

        SpectrumView pv = new SpectrumView(this);
        pv.setStyle(Integer.parseInt(id));
        pv.setSymmetry("center");
        int pi = Math.max(0, Math.min(prefs.getInt("visPalette", 4), PALETTES.length - 1));
        int[] pal = PALETTES[pi];
        if (pi == 0) pal = new int[]{0xFF1E6F8C, 0xFF3BC9F5, 0xFFCFF6FF};
        pv.setPalette(pal[0], pal[1], pal[2], PALETTE_NAMES[pi].equals("Радуга"));
        pv.setBandsInstant(new float[]{0.9f, 0.7f, 0.55f, 0.45f, 0.6f, 0.8f, 0.65f, 0.4f,
                0.3f, 0.5f, 0.75f, 0.9f, 0.6f, 0.35f, 0.25f, 0.45f,
                0.7f, 0.85f, 0.5f, 0.3f, 0.4f, 0.6f, 0.45f, 0.3f});
        cell.addView(pv, new LinearLayout.LayoutParams(dp(64), dp(40)));

        TextView t = label(name, 9, muted);
        t.setGravity(Gravity.CENTER);
        cell.addView(t);
        final int styleId = Integer.parseInt(id);
        styleCells.add(cell);
        styleIds.add(styleId);
        cell.setOnClickListener(v -> {
            prefs.edit().putInt("visStyle", styleId).apply();
            applyVisSettings();
            refreshSymLabels();
            refreshStyleCells(styleId);
        });
        return cell;
    }

    /** Marks the active style: the previews have no other selection state. */
    private void refreshStyleCells(int active) {
        for (int i = 0; i < styleCells.size(); i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(12));
            boolean on = styleIds.get(i) == active;
            g.setColor(on ? withAlpha(accent, 38) : Color.TRANSPARENT);
            if (on) g.setStroke(2, accent);
            styleCells.get(i).setBackground(g);
        }
    }

    private LinearLayout buildBrowser() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(bg);
        box.setPadding(dp(14), dp(10), dp(14), dp(10));

        browserPath = label("", 12, ink);
        browserPath.setSingleLine(true);
        box.addView(browserPath);

        browserList = new LinearLayout(this);
        browserList.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(browserList);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView add = chip("Добавить эту папку");
        add.setGravity(Gravity.CENTER);
        TextView cancel = chip("Отмена");
        cancel.setGravity(Gravity.CENTER);
        add.setOnClickListener(v -> {
            java.util.Set<String> next = new java.util.HashSet<>(chosenFolders());
            next.add(browseDir.endsWith("/") ? browseDir : browseDir + "/");
            prefs.edit().putStringSet("foldersOn", next).apply();
            hideBrowser();
            loadLibrary();
        });
        cancel.setOnClickListener(v -> hideBrowser());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(8);
        actions.addView(add, lp);
        actions.addView(cancel, lp2);
        box.addView(actions);
        return box;
    }

    private void showBrowser(String dir) {
        browseDir = dir;
        browserPane.setVisibility(View.VISIBLE);
        fillBrowser();
    }

    private void hideBrowser() {
        if (browserPane != null) browserPane.setVisibility(View.GONE);
    }

    private void fillBrowser() {
        browserPath.setText(browseDir);
        browserList.removeAllViews();
        java.io.File dir = new java.io.File(browseDir);
        String parent = dir.getParent();
        if (parent != null && !parent.equals("/")) {
            TextView up = label("..", 14, muted);
            up.setPadding(0, dp(8), 0, dp(8));
            up.setOnClickListener(v -> showBrowser(parent));
            browserList.addView(up);
        }
        java.io.File[] children = dir.listFiles(f -> f.isDirectory() && !f.getName().startsWith("."));
        if (children != null) {
            java.util.Arrays.sort(children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (java.io.File child : children) {
                TextView row = label(child.getName(), 14, ink);
                row.setPadding(0, dp(8), 0, dp(8));
                row.setOnClickListener(v -> showBrowser(child.getAbsolutePath()));
                browserList.addView(row);
            }
        }
    }

    private LinearLayout card(LinearLayout list, String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(withAlpha(card, darkTheme ? 0xE6 : 0xF2));
        g.setCornerRadius(dp(16));
        box.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        list.addView(box, lp);
        TextView head = label(title, 11, muted);
        head.setLetterSpacing(0.14f);
        head.setAllCaps(true);
        box.addView(head);
        return box;
    }

    /** A section header that folds its content away: keeps the settings list short. */
    private LinearLayout collapsible(LinearLayout parent, String title, boolean expanded) {
        TextView head = sectionLabel(expanded ? title + "  \u25B4" : title + "  \u25BE");
        parent.addView(head);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setVisibility(expanded ? View.VISIBLE : View.GONE);
        head.setOnClickListener(v -> {
            boolean show = box.getVisibility() != View.VISIBLE;
            box.setVisibility(show ? View.VISIBLE : View.GONE);
            head.setText(title + (show ? "  \u25B4" : "  \u25BE"));
        });
        parent.addView(box);
        return box;
    }

    private TextView sectionLabel(String text) {
        TextView t = label(text, 11.5f, muted);
        t.setLetterSpacing(0.08f);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(48));
        t.setPadding(0, dp(20), 0, dp(8));
        return t;
    }

    private View scrollWrap(View content) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(content);
        return scroll;
    }

    private View chipRow(String[][] options, java.util.function.Consumer<String> onPick) {
        FlowLayout flow = new FlowLayout(this, dp(8));
        for (String[] opt : options) {
            TextView chipView = chip(opt[1]);
            chipView.setOnClickListener(v -> onPick.accept(opt[0]));
            flow.addView(chipView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return flow;
    }

    /** Same as chipRowInt, for preferences stored as strings. */
    private View chipRowStr(String[][] options, String prefKey, String def,
                            java.util.function.Consumer<String> onPick) {
        FlowLayout flow = new FlowLayout(this, dp(8));
        java.util.List<TextView> views = new java.util.ArrayList<>();
        String current = prefs.getString(prefKey, def);
        for (String[] opt : options) {
            TextView chipView = chip(opt[1]);
            chipLook(chipView, opt[0].equals(current));
            views.add(chipView);
            chipView.setOnClickListener(v -> {
                prefs.edit().putString(prefKey, opt[0]).apply();
                for (int i = 0; i < views.size(); i++) {
                    chipLook(views.get(i), options[i][0].equals(opt[0]));
                }
                onPick.accept(opt[0]);
            });
            flow.addView(chipView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return flow;
    }

    /** Chip row backed by an int preference: the active chip is highlighted and follows taps. */
    private View chipRowInt(String[][] options, String prefKey, int def,
                            java.util.function.Consumer<String> onPick) {
        FlowLayout flow = new FlowLayout(this, dp(8));
        java.util.List<TextView> views = new java.util.ArrayList<>();
        int current = prefs.getInt(prefKey, def);
        for (String[] opt : options) {
            TextView chipView = chip(opt[1]);
            chipLook(chipView, Integer.parseInt(opt[0]) == current);
            views.add(chipView);
            chipView.setOnClickListener(v -> {
                int value = Integer.parseInt(opt[0]);
                prefs.edit().putInt(prefKey, value).apply();
                for (int i = 0; i < views.size(); i++) {
                    chipLook(views.get(i), Integer.parseInt(options[i][0]) == value);
                }
                onPick.accept(opt[0]);
            });
            flow.addView(chipView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return flow;
    }

    private View slider(String key, String title, float min, float max, float def) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView lab = label(title + " " + String.format(java.util.Locale.US, "%.2f", prefs.getFloat(key, def)), 11, muted);
        lab.setPadding(0, dp(10), 0, 0);
        col.addView(lab);
        SeekBar bar = new SeekBar(this);
        bar.setMax(Math.round((max - min) * 100));
        bar.setProgress(Math.round((prefs.getFloat(key, def) - min) * 100));
        // the slider lives in the theme's accent instead of the platform blue
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(withAlpha(ink, 30)));
        final long[] last = {0};
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int value, boolean fromUser) {
                if (!fromUser) return;
                lab.setText(title + " " + String.format(java.util.Locale.US, "%.2f", min + value / 100f));
                // live: the spectrum follows the thumb, not only the release
                long now = android.os.SystemClock.uptimeMillis();
                if (now - last[0] < 80) return;
                last[0] = now;
                prefs.edit().putFloat(key, min + value / 100f).apply();
                applyVisSettings();
                applyArtScrim();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {
                // keep the vertical scroll from stealing the drag
                if (sb.getParent() != null) sb.getParent().requestDisallowInterceptTouchEvent(true);
            }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                prefs.edit().putFloat(key, min + sb.getProgress() / 100f).apply();
                applyVisSettings();
                applyArtScrim();
            }
        });
        col.addView(bar);
        return col;
    }

    /** A switch as chips, same look as the spectrum options: the active one is filled. */
    private View toggleRow(String key, String title, boolean def) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(sectionLabel(title));
        box.addView(chipRowBool(key, def));
        return box;
    }

    private View chipRowBool(String prefKey, boolean def) {
        FlowLayout flow = new FlowLayout(this, dp(8));
        TextView off = chip("Выкл");
        TextView on = chip("Вкл");
        boolean cur = prefs.getBoolean(prefKey, def);
        chipLook(off, !cur);
        chipLook(on, cur);
        off.setOnClickListener(v -> {
            prefs.edit().putBoolean(prefKey, false).apply();
            chipLook(off, true);
            chipLook(on, false);
            applyToggle(prefKey);
        });
        on.setOnClickListener(v -> {
            prefs.edit().putBoolean(prefKey, true).apply();
            chipLook(off, false);
            chipLook(on, true);
            applyToggle(prefKey);
        });
        flow.addView(off, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        flow.addView(on, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return flow;
    }

    private void applyToggle(String key) {
        applyArtScrim();
        if (key.equals("hideControls")) applyControlsMode();
        if (key.equals("autoPip")) updatePipParams();
        update();
    }

    // ------------------------------------------------------------ update

    private void update() {
        if (title == null) return;
        wirePlayer();
        if (BuildVariant.VOID) {
            // standalone test app: global-mix visualizer instead of VisBridge; our
            // own player and the explicit capture take precedence (one slot)
            LocalPlayer source = PrismService.player();
            boolean ownSource = source != null && source.isPlaying() && source.visualizerActive();
            if (captureOn || ownSource) stopGlobalVisualizer();
            else startGlobalVisualizer();
        }
        if (!controlsInit) {
            controlsInit = true;
            applyControlsMode();
        }
        boolean granted = listenerGranted();
        updateBanner(granted);
        if (accessBtn != null) {
            accessBtn.setText(granted ? "Доступ к уведомлениям: выдан" : "Доступ к уведомлениям: не выдан - нажми");
        }

        MediaController c = MediaListenerService.current();
        if (c == null) {
            title.setText("Нет активного плеера");
            artist.setText(granted ? "Включи музыку в любом приложении" : "Нужен доступ к уведомлениям");
            appChip.setText("");
            applyBackdropFallback();
            if (playBtnT != null) playBtnT.setPlaying(false);
            actionsRow.removeAllViews();
            return;
        }

        MediaMetadata md = c.getMetadata();
        PlaybackState ps = c.getPlaybackState();

        String t = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_TITLE);
        String a = md == null ? null : md.getString(MediaMetadata.METADATA_KEY_ARTIST);
        String app = appLabel(c.getPackageName());

        title.setText(t != null && !t.isEmpty() ? t : app);
        artist.setText(a != null && !a.isEmpty() ? a : "");
        appChip.setText(prefs.getBoolean("showApp", true) ? app : "");

        Bitmap bmp = md == null ? null : md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (bmp == null && md != null) bmp = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
        miniArt.setImageBitmap(bmp);
        backdrop.setImageBitmap(bmp);

        boolean playing = ps != null && ps.getState() == PlaybackState.STATE_PLAYING;
        if (playBtnT != null) playBtnT.setPlaying(playing);
        long acts = ps == null ? 0 : ps.getActions();
        if (prevBtn != null) prevBtn.setAlpha((acts & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0 ? 1f : 0.3f);
        if (nextBtn != null) nextBtn.setAlpha((acts & PlaybackState.ACTION_SKIP_TO_NEXT) != 0 ? 1f : 0.3f);

        long dur = md == null ? 0 : md.getLong(MediaMetadata.METADATA_KEY_DURATION);
        long pos = ps == null ? 0 : ps.getPosition();
        seek.setMax((int) Math.max(dur, 1));
        if (!dragging) seek.setProgress((int) Math.max(0, Math.min(pos, dur)));
        timeNow.setText(clock(pos));
        timeEnd.setText(clock(dur));

        updateActions(c, playing);
        updateModes(c, ps);
        updateLikes(c, ps);
    }

    private void updateLikes(MediaController c, PlaybackState ps) {
        if (likeBtn == null) return;
        if (inPip) {
            likeBtn.setVisibility(View.GONE);
            dislikeBtn.setVisibility(View.GONE);
            return;
        }
        PlaybackState.CustomAction like = null, dislike = null;
        List<PlaybackState.CustomAction> custom = ps == null ? null : ps.getCustomActions();
        if (custom != null) {
            for (PlaybackState.CustomAction ca : custom) {
                String name = ca.getName() == null ? "" : ca.getName().toString().toLowerCase();
                if (name.contains("не нравится") || name.contains("dislike")) dislike = ca;
                else if (name.contains("нравится") || name.contains("like")) like = ca;
            }
        }
        boolean show = like != null || dislike != null;
        likeBtn.setVisibility(like != null ? View.VISIBLE : View.INVISIBLE);
        dislikeBtn.setVisibility(dislike != null ? View.VISIBLE : View.INVISIBLE);
        if (!show) return;

        boolean liked = false;
        if (like != null) {
            String name = like.getName().toString();
            liked = name.contains("Выбрано") && !name.contains("Не выбрано");
        }
        likeBtn.setOn(liked);

        final PlaybackState.CustomAction likeAction = like, dislikeAction = dislike;
        likeBtn.setOnClickListener(v -> {
            if (likeAction != null) c.getTransportControls().sendCustomAction(likeAction.getAction(), null);
        });
        dislikeBtn.setOnClickListener(v -> {
            if (dislikeAction != null) c.getTransportControls().sendCustomAction(dislikeAction.getAction(), null);
        });
    }

    /** Skips only when the player is settled, so it never answers "not available". */
    private void skip(MediaController c, boolean next) {
        PlaybackState ps = c.getPlaybackState();
        if (ps == null) return;
        int st = ps.getState();
        if (st == PlaybackState.STATE_BUFFERING || st == PlaybackState.STATE_SKIPPING_TO_NEXT
                || st == PlaybackState.STATE_SKIPPING_TO_PREVIOUS || st == PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM
                || st == PlaybackState.STATE_CONNECTING) return;
        long now = System.currentTimeMillis();
        if (now - lastSkip < 500) return;
        long action = next ? PlaybackState.ACTION_SKIP_TO_NEXT : PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if ((ps.getActions() & action) == 0) return;
        lastSkip = now;
        if (next) c.getTransportControls().skipToNext();
        else c.getTransportControls().skipToPrevious();
    }

    private void updateModes(MediaController c, PlaybackState ps) {
        if (modeRow == null) return;
        if (inPip) {
            modeRow.setVisibility(View.GONE);
            return;
        }
        PlaybackState.CustomAction shuffleAction = null, repeatAction = null;
        List<PlaybackState.CustomAction> custom = ps == null ? null : ps.getCustomActions();
        if (custom != null) {
            for (PlaybackState.CustomAction ca : custom) {
                String name = ca.getName() == null ? "" : ca.getName().toString().toLowerCase();
                if (name.contains("перемеш") || name.contains("shuffle") || name.contains("случайн")) shuffleAction = ca;
                else if (name.contains("повтор") || name.contains("repeat")) repeatAction = ca;
            }
        }
        // our own player keeps shuffle and repeat in-process: the same two buttons
        // work without publishing word-labelled custom actions to the system controls
        LocalPlayer own = PrismService.player();
        if (own != null && own.isSession(c.getSessionToken())) {
            shuffleBtn.setVisibility(View.VISIBLE);
            repeatBtn.setVisibility(View.VISIBLE);
            modeRow.setVisibility(View.VISIBLE);
            shuffleBtn.setOn(own.shuffleEnabled());
            repeatBtn.setRepeat(own.currentRepeat());
            shuffleBtn.setOnClickListener(v -> {
                own.toggleShuffle();
                shuffleBtn.setOn(own.shuffleEnabled());
            });
            repeatBtn.setOnClickListener(v -> {
                own.toggleRepeat();
                repeatBtn.setRepeat(own.currentRepeat());
            });
            return;
        }
        shuffleBtn.setVisibility(shuffleAction != null ? View.VISIBLE : View.GONE);
        repeatBtn.setVisibility(repeatAction != null ? View.VISIBLE : View.GONE);
        modeRow.setVisibility(shuffleAction != null || repeatAction != null ? View.VISIBLE : View.GONE);
        if (shuffleAction != null) {
            shuffleBtn.setOn(isOn(shuffleAction.getName().toString()));
            final String act = shuffleAction.getAction();
            shuffleBtn.setOnClickListener(v -> c.getTransportControls().sendCustomAction(act, null));
        }
        if (repeatAction != null) {
            repeatBtn.setRepeat(repeatState(repeatAction.getName().toString()));
            final String act = repeatAction.getAction();
            repeatBtn.setOnClickListener(v -> c.getTransportControls().sendCustomAction(act, null));
        }
    }

    private boolean isOn(String name) {
        String n = name.toLowerCase();
        if (n.contains("выкл") || n.contains("off") || n.contains("не выбрано")) return false;
        return n.contains("вкл") || n.contains("все") || n.contains("один") || n.contains("on") || n.contains("выбрано");
    }

    private int repeatState(String name) {
        String n = name.toLowerCase();
        if (n.contains("один") || n.contains("one")) return 2;
        if (n.contains("все") || n.contains("all")) return 1;
        return isOn(name) ? 1 : 0;
    }

    private void updateActions(MediaController c, boolean playing) {
        if (inPip) {
            if (actionsRow != null) actionsRow.removeAllViews();
            return;
        }
        PlaybackState ps = c.getPlaybackState();
        StringBuilder key = new StringBuilder(playing ? "p" : "s");
        if (ps != null) key.append(ps.getActions());
        List<PlaybackState.CustomAction> custom = ps == null ? null : ps.getCustomActions();
        if (custom != null) for (PlaybackState.CustomAction ca : custom) key.append(ca.getAction());
        String k = key.toString();
        if (k.equals(actionKey)) return;
        actionKey = k;

        actionsRow.removeAllViews();
        if (!prefs.getBoolean("showActions", true)) return;
        if (custom != null) {
            for (PlaybackState.CustomAction ca : custom) {
                String lower = ca.getName() == null ? "" : ca.getName().toString().toLowerCase();
                if (lower.contains("нравится") || lower.contains("like") || lower.contains("dislike")) continue;
                // players publish placeholder buttons while a track loads; they aren't actions
                if (lower.contains("недоступ") || lower.contains("unavailable")) continue;
                CharSequence name = ca.getName();
                TextView chip = chip(name == null ? "•" : name.toString());
                String action = ca.getAction();
                chip.setOnClickListener(v -> c.getTransportControls().sendCustomAction(action, null));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = dp(6);
                actionsRow.addView(chip, lp);
            }
        }
    }

    private String appLabel(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            if (pkg == null) return "";
            int dot = pkg.lastIndexOf('.');
            String tail = dot >= 0 ? pkg.substring(dot + 1) : pkg;
            return tail.isEmpty() ? pkg : Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
        }
    }

    private String clock(long millis) {
        long seconds = Math.max(0, millis) / 1000;
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60);
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }


    private LinearLayout.LayoutParams marginTop(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px;
        return lp;
    }

    private TextView label(String s, float size, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }

    private TextView glyph(String s, float size) {
        TextView v = label(s, size, ink);
        v.setGravity(Gravity.CENTER);
        v.setClickable(true);
        return v;
    }

    private TextView chip(String s) {
        TextView v = label(s, 11.5f, ink);
        v.setPadding(dp(14), dp(11), dp(14), dp(11));
        v.setMinHeight(dp(46));
        v.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(card);
        bg.setCornerRadius(dp(12));
        bg.setStroke(1, withAlpha(ink, 18));
        v.setBackground(bg);
        v.setClickable(true);
        return v;
    }

    private TextView tab(String s) {
        TextView v = label(s, 12, muted);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(12), 0, dp(12));
        v.setClickable(true);
        return v;
    }

    private void showCrash(Throwable e) {
        android.util.Log.e("Prism", "start failed", e);
        ScrollView scroll = new ScrollView(this);
        TextView tv = label("Prism Player\n\n" + android.util.Log.getStackTraceString(e), 11, 0xFFFF6B6B);
        tv.setPadding(dp(16), dp(16), dp(16), dp(16));
        scroll.addView(tv);
        setContentView(scroll);
    }
}
