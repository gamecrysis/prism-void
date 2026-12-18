package dev.prism.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

/**
 * The spectrum behind everything: bars, wave, ribbon, dots or a radial ring,
 * fed by the Visualizer (the global mix or our own playback).
 */
public class SpectrumView extends View {

    public static final int BARS = 0, WAVE = 1, RIBBON = 2, DOTS = 3, RADIAL = 4,
            AREA = 5, LINES = 6, CRYSTAL = 7, DUAL = 8, GEOMETRIC = 9, DOTWAVE = 10,
            ORBIT = 11, MERIDIAN = 12, LIQUID = 13, HALO = 14;

    private static final int BANDS = 24;
    private final float[] target = new float[BANDS];
    private final float[] smooth = new float[BANDS];
    private final float[] peak = new float[BANDS];
    private final float[] mx = new float[64];
    private final float[] my = new float[64];
    private final Path contour = new Path();
    private final Path brightArc = new Path();
    private final Shader[] meridShaders = new Shader[7];
    private float meridW = -1;
    private int meridKey = 0;
    private Shader coreShader;
    private float coreR = -1, coreX = -1, coreY = -1;
    private Shader haloRibbonShader, haloSweepShader;
    private float haloRibbonW = -1, haloSweepR = -1, haloX = -1, haloY = -1;
    private final int[] haloColors = new int[9];
    private int haloTheme = 0; // 0 the app theme, 1 rainbow
    private final Path haloPath = new Path();
    private final Path haloTop = new Path();
    private final Path haloBand = new Path();
    private final float[] haloTip = new float[144];
    private float[] boostA, boostP;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int cLow = 0xFF1E6F8C;
    private int cMid = 0xFF3BC9F5;
    private int cHigh = 0xFFCFF6FF;
    private boolean rainbow = false;
    private int baseLow = 0xFF1E6F8C, baseMid = 0xFF3BC9F5, baseHigh = 0xFFCFF6FF;
    private boolean baseRainbow = false;
    private int colorTheme = 0;
    private int extraStyle = -1;
    private int extraPlacement = 0; // 0 off, 1 background, 2 foreground, 3 inside circle, 4 outside circle
    private float extraOpacity = 0.5f;
    private int reflMode = 0;   // 0 off, 1 mirror Y, 2 mirror X, 3 both, 4 radial echoes
    private int reflWhere = 0;  // 0 same size, 1 inside, 2 outside
    private int reflCount = 1;
    private float reflAlpha = 0.35f;
    private int extraReflMode = 0;
    private int extraReflCount = 1;
    private float extraReflAlpha = 0.35f;
    private float extraBrightness = 1f, extraSaturation = 1f;
    private final Paint layerPaint = new Paint();
    private ColorMatrixColorFilter layerFilter;
    private float filterB = -1, filterS = -1;
    private float holoShift = 0;
    private final float[] hsvTmp = new float[3];
    private final Path clipPath = new Path();
    private boolean connected = false;
    private int style = RADIAL;
    private String symmetry = "center"; // off, center, bottom
    private boolean lrMirror = false;
    private String lrCenter = "high";
    private float density = 1f;
    private float gain = 1f;
    private float[] eq = {1f, 1f, 1f, 1f, 1f};
    private float gamma = 1f;
    private float centerY = 0.5f;
    private float bottomInset = 0;
    private long lastFrameNs = 0;
    private float frameDt = 0.0167f;
    private final float[] orbitLevels = new float[BANDS];
    private final float[] orbitHues = new float[BANDS];
    private final Path orbitPath = new Path();
    // smoothing is temporal and separate from the geometry: it never removes a peak,
    // it only decides how fast the envelope follows the signal
    private static final float ATTACK_TAU = 0.024f;   // s, reaction to a louder band
    private static final float RELEASE_TAU = 0.084f;  // s, how fast it falls back
    private static final float PEAK_FALL_PER_SEC = 0.72f;

    private float smoothing = 1f;

    /** >1 smoother and slower, <1 snappier: how fast the envelope follows the signal. */
    public void setSmoothing(float s) {
        smoothing = Math.max(0.2f, Math.min(4f, s));
        invalidate();
    }

    private int repeat = 1;
    public void setRepeat(int r) { repeat = Math.max(1, Math.min(4, r)); invalidate(); }

    private int colorMode = 0;
    public void setColorMode(int m) { colorMode = m; invalidate(); }

    private int haloMode = 0;
    public void setHaloMode(int m) { haloMode = m; invalidate(); }

    public SpectrumView(Context c) { super(c); }

    public SpectrumView(Context c, AttributeSet a) { super(c, a); }

    public void setPalette(int low, int mid, int high, boolean spectrum) {
        baseLow = low;
        baseMid = mid;
        baseHigh = high;
        baseRainbow = spectrum;
        applyColors();
        invalidate();
    }

    /** 0 Standard, 1 Rainbow, 2 Holo, 3 Mono, 4 Neon, 5 Iridescent. */
    public void setColorTheme(int theme) {
        colorTheme = theme;
        applyColors();
        invalidate();
    }

    /** Independent extra layer: placement 0 off, 1 background, 2 foreground, 3 inside circle, 4 outside. */
    public void setExtraLayer(int styleId, int placement, float opacity) {
        extraStyle = styleId;
        extraPlacement = placement;
        extraOpacity = opacity;
        invalidate();
    }

    /** Reflections of the same geometry and data: mode, scale, repeats and brightness. */
    public void setReflections(int mode, int where, int count, float alpha) {
        reflMode = mode;
        reflWhere = where;
        reflCount = Math.max(1, Math.min(3, count));
        reflAlpha = alpha;
        invalidate();
    }

    /** The extra layer has its own reflections, independent of the main ones. */
    public void setExtraReflections(int mode, int count, float alpha) {
        extraReflMode = mode;
        extraReflCount = Math.max(1, Math.min(3, count));
        extraReflAlpha = alpha;
        invalidate();
    }

    /** Independent brightness and saturation of the extra layer. */
    public void setExtraTone(float brightness, float saturation) {
        extraBrightness = brightness;
        extraSaturation = saturation;
        invalidate();
    }

    private void applyColors() {
        cLow = baseLow;
        cMid = baseMid;
        cHigh = baseHigh;
        rainbow = baseRainbow;
        switch (colorTheme) {
            case 1:
                rainbow = true;
                cLow = 0xFFF43F5E;
                cMid = 0xFF22C55E;
                cHigh = 0xFF3B82F6;
                break;
            case 2: // Holo: pastel spectral, drifting hue, layers get their own tint
                rainbow = true;
                cLow = rotateHue(blend(baseLow, 0xFFA78BFA, 0.55f), holoShift);
                cMid = rotateHue(blend(baseMid, 0xFF67E8F9, 0.55f), holoShift);
                cHigh = rotateHue(blend(baseHigh, 0xFFFBCFE8, 0.55f), holoShift);
                break;
            case 3: // Mono
                rainbow = false;
                cLow = withAlpha(0xFFFFFFFF, 70);
                cMid = 0xFFFFFFFF;
                cHigh = 0xFFFFFFFF;
                break;
            case 4: // Neon
                rainbow = false;
                cLow = boost(baseLow);
                cMid = boost(baseMid);
                cHigh = boost(baseHigh);
                break;
            case 5: // Iridescent
                rainbow = false;
                cLow = blend(baseLow, 0xFFA78BFA, 0.45f);
                cMid = blend(baseMid, 0xFF5EEAD4, 0.45f);
                cHigh = blend(baseHigh, 0xFFF9A8D4, 0.45f);
                break;
            default:
                break;
        }
        updateHaloColors();
    }

    private int boost(int color) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(color, hsv);
        hsv[1] = Math.min(1f, hsv[1] * 1.45f + 0.1f);
        hsv[2] = Math.min(1f, hsv[2] * 1.15f);
        return android.graphics.Color.HSVToColor(hsv);
    }

    private int rotateHue(int color, float deg) {
        android.graphics.Color.colorToHSV(color, hsvTmp);
        hsvTmp[0] = (hsvTmp[0] + deg) % 360f;
        return android.graphics.Color.HSVToColor(hsvTmp);
    }

    private ColorMatrixColorFilter layerFilter() {
        if (layerFilter == null || filterB != extraBrightness || filterS != extraSaturation) {
            filterB = extraBrightness;
            filterS = extraSaturation;
            float s = extraSaturation;
            float b = extraBrightness;
            ColorMatrix cm = new ColorMatrix(new float[]{
                    0.213f * b + 0.787f * s * b, 0.715f * b - 0.715f * s * b, 0.072f * b - 0.072f * s * b, 0, 0,
                    0.213f * b - 0.213f * s * b, 0.715f * b + 0.285f * s * b, 0.072f * b - 0.072f * s * b, 0, 0,
                    0.213f * b - 0.213f * s * b, 0.715f * b - 0.715f * s * b, 0.072f * b + 0.928f * s * b, 0, 0,
                    0, 0, 0, 1, 0});
            layerFilter = new ColorMatrixColorFilter(cm);
        }
        return layerFilter;
    }

    public void setStyle(int s) { style = s; invalidate(); }

    public void setSymmetry(String s) { symmetry = s; invalidate(); }

    public void setDensity(float d) { density = d; invalidate(); }

    public void setLrMirror(boolean m) { lrMirror = m; invalidate(); }

    public void setLrCenter(String c) { lrCenter = c; invalidate(); }

    public void setGain(float g) { gain = g; invalidate(); }

    public void setEq(float[] e) { eq = e; invalidate(); }

    public void setGamma(float g) { gamma = g; invalidate(); }

    public void setCenterY(float y) { centerY = y; invalidate(); }

    /** Keeps the linear spectra above the controls bar (0 when the controls are hidden). */
    public void setBottomInset(float px) {
        if (px == bottomInset) return;
        bottomInset = px;
        invalidate();
    }

    /** Per-band equalizer (5 bands spread over all bins) and the response curve. */
    private float shape(float amp, float pos) {
        float t = clamp(pos / (BANDS - 1) * 4, 0, 4);
        int i = Math.min((int) t, 3);
        float f = t - i;
        float g = eq[i] + (eq[Math.min(i + 1, 4)] - eq[i]) * f;
        return (float) Math.pow(clamp(amp * g, 0f, 1f), gamma);
    }

    public void setConnected(boolean on) { connected = on; invalidate(); }

    public void setBands(float[] bands) {
        for (int i = 0; i < BANDS; i++) target[i] = i < bands.length ? bands[i] : 0;
        invalidate();
    }

    /** Drops the picture to silence: nothing plays, so nothing should stay frozen. */
    public void clearBands() {
        java.util.Arrays.fill(target, 0);
        java.util.Arrays.fill(smooth, 0);
        java.util.Arrays.fill(peak, 0);
        invalidate();
    }

    /** Shows a value at once, no attack/release smoothing (for the tiny previews in settings). */
    public void setBandsInstant(float[] bands) {
        setBands(bands);
        for (int i = 0; i < BANDS; i++) {
            smooth[i] = target[i];
            peak[i] = target[i];
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Time-based smoothing: the same feel at 60, 90 or 120 Hz.
        long now = System.nanoTime();
        float dt = lastFrameNs == 0 ? 0.0167f : Math.min((now - lastFrameNs) / 1e9f, 0.1f);
        lastFrameNs = now;
        frameDt = dt;
        // separate attack and release, taus chosen to match the old 60 Hz feel (0.5 / 0.18)
        float attack = 1f - (float) Math.exp(-dt / (ATTACK_TAU * smoothing));
        float release = 1f - (float) Math.exp(-dt / (RELEASE_TAU * smoothing));

        if (colorTheme == 2) {
            // Holo drifts its hue slowly; the geometry still comes from the audio only
            holoShift = (holoShift + 0.4f) % 360f;
            applyColors();
        }

        for (int i = 0; i < BANDS; i++) {
            smooth[i] += (target[i] - smooth[i]) * (target[i] > smooth[i] ? attack : release);
            peak[i] = Math.max(smooth[i], peak[i] - PEAK_FALL_PER_SEC * dt);
        }

        boolean centered = symmetry.equals("center");
        boolean down = !symmetry.equals("off");
        // linear spectra live above the controls; circular ones keep their own centre
        float areaH = Math.max(h - bottomInset, h * 0.40f);
        float baseY = centered ? areaH * 0.5f : areaH * 0.78f;
        float room = centered ? areaH * 0.40f : areaH * 0.30f;
        // on a tall portrait screen height alone would stretch the linear spectra:
        // keep the amplitude proportional to the narrower side as well
        room = Math.min(room, w * (centered ? 0.30f : 0.22f));
        int n = Math.max(8, Math.min(64, Math.round(w / (11 * getResources().getDisplayMetrics().density) * density)));
        float step = w / n;

        float[] amps = new float[n];
        float[] pks = new float[n];
        float[] hues = new float[n];
        for (int i = 0; i < n; i++) {
            float fold = Math.abs(i - (n - 1) / 2f) / Math.max((n - 1) / 2f, 1);
            float bp = lrMirror
                    ? (lrCenter.equals("high") ? (BANDS - 1) * (1 - fold) : (BANDS - 1) * fold)
                    : i * (BANDS - 1f) / Math.max(n - 1, 1);
            int lo = (int) Math.floor(bp);
            int hi = Math.min(lo + 1, BANDS - 1);
            float fr = bp - lo;
            amps[i] = shape(clamp((smooth[lo] + (smooth[hi] - smooth[lo]) * fr) * gain, 0f, 1f), bp);
            pks[i] = shape(clamp((peak[lo] + (peak[hi] - peak[lo]) * fr) * gain, 0f, 1f), bp);
            hues[i] = bp / (BANDS - 1);
            // how the colour is distributed: by frequency (default), one colour,
            // along the geometry, or the inverse of the frequency order
            if (colorMode == 1) hues[i] = 0.5f;
            else if (colorMode == 2) hues[i] = i / (float) Math.max(n - 1, 1);
            else if (colorMode == 4) hues[i] = 1f - hues[i];
        }
        if (colorTheme == 2) {
            for (int i = 0; i < n; i++) hues[i] = (hues[i] + holoShift / 300f) % 1f;
        }

        if (extraPlacement == 1) {
            drawExtra(canvas, w, h, n, step, amps, pks, hues, centered, down, baseY, room);
        }
        drawReflections(canvas, w, h, n, step, amps, pks, hues, centered, down, baseY, room,
                style, reflMode, reflCount, reflAlpha);
        drawStyle(canvas, style, w, h, n, step, amps, pks, hues, centered, down, baseY, room);
        if (extraPlacement >= 2) {
            drawExtra(canvas, w, h, n, step, amps, pks, hues, centered, down, baseY, room);
        }

        if (style != RADIAL && style != DUAL && style != HALO) {
            paint.setShader(null);
            paint.setColor(withAlpha(cMid, 90));
            canvas.drawRect(0, baseY, w, baseY + 1.5f, paint);
            if (centered) {
                paint.setColor(withAlpha(cMid, 35));
                canvas.drawRect(0, baseY - 2, w, baseY + 3.5f, paint);
            }
        }

        if (connected) postInvalidateOnAnimation();
    }

    public static boolean isCircular(int st) {
        return st == RADIAL || st == DUAL || st == ORBIT || st == MERIDIAN || st == HALO;
    }

    private void drawStyle(Canvas canvas, int st, float w, float h, int n, float step, float[] amps,
                           float[] pks, float[] hues, boolean centered, boolean down, float baseY, float room) {
        if (st == WAVE) {
            wave(canvas, w, baseY, room, n, step, amps, centered, down);
        } else if (st == RIBBON) {
            ribbon(canvas, baseY, room, n, step, amps, centered, down);
        } else if (st == DOTS) {
            dots(canvas, baseY, room, n, step, amps, hues, centered, down);
        } else if (st == RADIAL || st == DUAL) {
            radial(canvas, w, h, centered, down, st == DUAL);
        } else if (st == AREA) {
            area(canvas, w, baseY, room, n, step, amps, centered, down);
        } else if (st == LINES) {
            lines(canvas, baseY, room, n, step, amps, hues, centered, down);
        } else if (st == CRYSTAL) {
            crystal(canvas, baseY, room, n, step, amps, hues, centered, down);
        } else if (st == GEOMETRIC) {
            geometric(canvas, w, baseY, room, n, step, amps, hues, centered, down);
        } else if (st == DOTWAVE) {
            dotWave(canvas, baseY, room, n, step, amps, hues, centered, down);
        } else if (st == ORBIT) {
            orbit(canvas, w, h, n, amps, hues, down);
        } else if (st == MERIDIAN) {
            meridian(canvas, w, h, centered);
        } else if (st == LIQUID) {
            liquid(canvas, w, baseY, room, n, step, amps, hues, centered, down);
        } else if (st == HALO) {
            halo(canvas, w, h, n, step, amps, hues);
        } else {
            bars(canvas, baseY, room, n, step, amps, pks, hues, centered, down);
        }
    }

    /**
     * Extra visual layer around the main one: same spectrum data, own style,
     * placement and opacity. Inside the circle it is clipped to the inner disc
     * and scaled to the available radius; outside it is clipped out of the disc.
     */
    private void drawExtra(Canvas canvas, float w, float h, int n, float step, float[] amps, float[] pks,
                           float[] hues, boolean centered, boolean down, float baseY, float room) {
        if (extraStyle < 0 || extraPlacement == 0) return;
        float innerScale = 1f;
        int save = canvas.save();
        if (extraPlacement == 3 || extraPlacement == 4) {
            float cx = w / 2;
            float cy = h * centerY;
            float R = Math.min(w, h) * 0.5f - 8 * getResources().getDisplayMetrics().density;
            float r = R * 0.40f * (extraPlacement == 3 ? 0.78f : 1f);
            clipPath.reset();
            clipPath.addCircle(cx, cy, r, Path.Direction.CW);
            if (extraPlacement == 3) {
                canvas.clipPath(clipPath);
                // exact fit: the layer geometry stays inside the circle
                innerScale = r / (Math.min(w, h) * 0.5f);
                canvas.translate(cx, cy);
                canvas.scale(innerScale, innerScale);
                canvas.translate(-cx, -cy);
            } else {
                canvas.clipOutPath(clipPath);
            }
        }
        // keep the extra layer on the same axis as the main one: circular styles centre
        // on the screen, linear ones on the area above the controls
        float areaH = Math.max(h - bottomInset, h * 0.40f);
        float mainCenter = isCircular(style) ? h * centerY : areaH * (centered ? 0.5f : 0.78f);
        float extraCenter = isCircular(extraStyle) ? h * centerY : areaH * (centered ? 0.5f : 0.78f);
        canvas.translate(0, mainCenter - extraCenter);
        float[] a2 = amps;
        float[] p2 = pks;
        if (extraPlacement == 3) {
            // Inside the circle everything is drawn at innerScale: expand the levels
            // with the same exponent so quiet bands stay visible and loud ones keep
            // their order (a linear boost would clip everything above 1/scale).
            if (boostA == null || boostA.length < n) boostA = new float[n];
            if (boostP == null || boostP.length < n) boostP = new float[n];
            for (int i = 0; i < n; i++) {
                boostA[i] = (float) Math.pow(amps[i], innerScale);
                boostP[i] = (float) Math.pow(pks[i], innerScale);
            }
            a2 = boostA;
            p2 = boostP;
        }
        int alpha = (int) (255 * Math.max(0.05f, Math.min(1f, extraOpacity)));
        layerPaint.reset();
        layerPaint.setAlpha(alpha);
        if (extraBrightness != 1f || extraSaturation != 1f) layerPaint.setColorFilter(layerFilter());
        int layer = canvas.saveLayer(0, 0, w, h, layerPaint);
        drawStyle(canvas, extraStyle, w, h, n, step, a2, p2, hues, centered, down, baseY, room);
        canvas.restoreToCount(layer);
        drawReflections(canvas, w, h, n, step, amps, pks, hues, centered, down, baseY, room,
                extraStyle, extraReflMode, extraReflCount, extraReflAlpha);
        canvas.restoreToCount(save);
    }

    /**
     * Reflections: the same style drawn again with a mirror, repeat and fading,
     * so they always follow the real spectrum instead of animating on their own.
     */
    private void drawReflections(Canvas canvas, float w, float h, int n, float step, float[] amps,
                                 float[] pks, float[] hues, boolean centered, boolean down,
                                 float baseY, float room, int st, int mode, int count, float alpha) {
        if (mode == 0) return;
        float cx = w / 2;
        float cy = h * centerY;
        float s = reflWhere == 1 ? 0.82f : reflWhere == 2 ? 1.15f : 1f;
        for (int r = 1; r <= count; r++) {
            float att = (float) Math.pow(alpha, r);
            int save = canvas.save();
            canvas.translate(cx, cy);
            canvas.scale(s, s);
            if (mode == 1 || mode == 3) canvas.scale(1f, -1f);
            if (mode == 2 || mode == 3) canvas.scale(-1f, 1f);
            if (mode == 4) canvas.rotate(360f / (count + 1) * r);
            canvas.translate(-cx, -cy);
            int layer = canvas.saveLayerAlpha(0, 0, w, h, (int) (255 * att));
            drawStyle(canvas, st, w, h, n, step, amps, pks, hues, centered, down, baseY, room);
            canvas.restoreToCount(layer);
            canvas.restoreToCount(save);
        }
    }

    private void bars(Canvas canvas, float baseY, float room, int n, float step, float[] amps, float[] pks,
                      float[] hues, boolean centered, boolean down) {
        float barW = Math.max(step * 0.55f, 2);
        for (int i = 0; i < n; i++) {
            float x = i * step + (step - barW) / 2;
            float hue = hues[i];
            int color = rainbow ? android.graphics.Color.HSVToColor(new float[]{hue * 300f, 0.75f, 1f}) : blend(cMid, cHigh, (1 - hue) * 0.5f);
            float barH = Math.max(amps[i] * room, 2);

            paint.setShader(new LinearGradient(0f, baseY - room, 0f, baseY,
                    color, withAlpha(color, 40), Shader.TileMode.CLAMP));
            rect.set(x, baseY - barH, x + barW, baseY);
            canvas.drawRoundRect(rect, barW / 2, barW / 2, paint);

            if (down) {
                paint.setShader(new LinearGradient(0f, baseY, 0f, baseY + room,
                        withAlpha(color, centered ? 60 : 30), withAlpha(color, 0), Shader.TileMode.CLAMP));
                rect.set(x, baseY, x + barW, baseY + barH * (centered ? 1f : 0.45f));
                canvas.drawRoundRect(rect, barW / 2, barW / 2, paint);
            }

            paint.setShader(null);
            paint.setColor(withAlpha(0xFFFFFFFF, 200));
            canvas.drawRect(x, baseY - pks[i] * room - 3, x + barW, baseY - pks[i] * room - 1, paint);
        }
    }

    private void wave(Canvas canvas, float w, float baseY, float room, int n, float step, float[] amps,
                      boolean centered, boolean down) {
        Path line = new Path();
        Path fill = new Path();
        for (int i = 0; i < n; i++) {
            float x = i * step + step / 2;
            float y = baseY - amps[i] * room;
            if (i == 0) {
                line.moveTo(x, y);
                fill.moveTo(x, baseY);
                fill.lineTo(x, y);
            } else {
                line.lineTo(x, y);
                fill.lineTo(x, y);
            }
        }
        if (down) {
            float scale = centered ? 1f : 0.4f;
            for (int i = n - 1; i >= 0; i--) fill.lineTo(i * step + step / 2, baseY + amps[i] * room * scale);
        } else {
            fill.lineTo(w, baseY);
            fill.lineTo(0, baseY);
        }
        fill.close();

        paint.setShader(null);
        paint.setColor(withAlpha(cMid, 60));
        canvas.drawPath(fill, paint);
        paint.setColor(cHigh);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        canvas.drawPath(line, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void ribbon(Canvas canvas, float baseY, float room, int n, float step, float[] amps,
                        boolean centered, boolean down) {
        Path upper = new Path();
        for (int i = 0; i < n; i++) {
            float x = i * step + step / 2;
            float y = baseY - amps[i] * room;
            if (i == 0) upper.moveTo(x, y);
            else upper.lineTo(x, y);
        }
        Path band = new Path(upper);
        for (int i = n - 1; i >= 0; i--) {
            band.lineTo(i * step + step / 2, baseY - amps[i] * room * 0.3f);
        }
        band.close();

        paint.setShader(new LinearGradient(0f, baseY - room, 0f, baseY,
                blend(cMid, cHigh, 0.3f), withAlpha(cMid, 20), Shader.TileMode.CLAMP));
        canvas.drawPath(band, paint);
        paint.setShader(null);

        if (down) {
            canvas.save();
            canvas.scale(1f, -1f, 0f, baseY);
            paint.setColor(withAlpha(cMid, centered ? 80 : 50));
            canvas.drawPath(band, paint);
            canvas.restore();
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.5f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(cHigh);
        canvas.drawPath(upper, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void dots(Canvas canvas, float baseY, float room, int n, float step, float[] amps, float[] hues,
                      boolean centered, boolean down) {
        int rows = Math.max(8, Math.min(32, Math.round(room / (10 * getResources().getDisplayMetrics().density))));
        float pitch = room / rows;
        float maxR = Math.max(Math.min(pitch * 0.30f, step * 0.30f), 1.2f);
        float lowerAlpha = centered ? 0.5f : 0.25f;
        for (int i = 0; i < n; i++) {
            float cx = i * step + step / 2;
            float lit = amps[i] * rows;
            int hueColor = blend(cMid, cHigh, (1 - hues[i]) * 0.5f);
            for (int row = 0; row < rows; row++) {
                float frac = clamp(lit - row, 0f, 1f);
                float tier = row / (float) rows;
                int base = tier < 0.55f ? blend(cLow, hueColor, 0.6f)
                        : tier < 0.8f ? blend(hueColor, 0xFFFFFFFF, 0.3f)
                        : 0xFFFFFFFF;
                float r = maxR * (0.45f + 0.55f * frac);
                paint.setColor(frac > 0 ? withAlpha(base, (int) (60 + 190 * frac)) : withAlpha(cLow, 28));
                canvas.drawCircle(cx, baseY - (row + 0.5f) * pitch, r, paint);
                if (down) {
                    paint.setColor(frac > 0 ? withAlpha(base, (int) ((30 + 90 * frac) * lowerAlpha * 2)) : withAlpha(cLow, 12));
                    canvas.drawCircle(cx, baseY + (row + 0.5f) * pitch, r, paint);
                }
            }
        }
    }

    private void radial(Canvas canvas, float w, float h, boolean centered, boolean down, boolean dual) {
        float cx = w / 2;
        float cy = h * centerY;
        float dp = getResources().getDisplayMetrics().density;
        float R = Math.min(w, h) * 0.5f - 8 * dp;
        float r0 = R * 0.5f;
        int count = Math.max(24, Math.min(96, Math.round(48 * density)));
        float reach = Math.max(Math.min(R * 0.42f, R - r0 - 2), 4);

        float[] amps = new float[count];
        for (int i = 0; i < count; i++) {
            float pos;
            if (lrMirror) {
                // two halves, each running from the top of the circle downwards
                float deg = i * 360f / count - 90f;
                float t = deg < 90f ? (deg + 90f) / 180f : (270f - deg) / 180f;
                pos = lrCenter.equals("high") ? (BANDS - 1) * (1 - t) : (BANDS - 1) * t;
            } else {
                pos = ((i * repeat) % count) * (BANDS - 1f) / Math.max(count - 1, 1);
            }
            int lo = (int) Math.floor(pos);
            int hi = Math.min(lo + 1, BANDS - 1);
            amps[i] = shape(clamp((smooth[lo] + (smooth[hi] - smooth[lo]) * (pos - lo)) * gain, 0f, 1f), pos);
        }
        float spokeW = Math.min(Math.max(R * 0.02f, 2f),
                Math.max((float) (2 * Math.PI * r0 / count * 0.85), 1.2f));

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);

        // faint guide ring
        paint.setStrokeWidth(1f);
        paint.setColor(withAlpha(cMid, 40));
        canvas.drawCircle(cx, cy, r0, paint);

        // the ribbon through the spoke tips
        Path ring = new Path();
        for (int i = 0; i < count; i++) {
            float a = (float) (i * 2 * Math.PI / count - Math.PI / 2);
            float rr = r0 + Math.max(amps[i] * reach, 1.5f);
            float x = cx + (float) Math.cos(a) * rr;
            float y = cy + (float) Math.sin(a) * rr;
            if (i == 0) ring.moveTo(x, y);
            else ring.lineTo(x, y);
        }
        ring.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(cLow, 30));
        canvas.drawPath(ring, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f);
        paint.setShader(rainbow
                ? new LinearGradient(cx - R, 0, cx + R, 0, rainbowStops(), null, Shader.TileMode.CLAMP)
                : new LinearGradient(cx - R, 0, cx + R, 0,
                        new int[]{cLow, cMid, cHigh}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(ring, paint);
        paint.setShader(null);

        // centre glow, driven by the bass
        float bass = smooth[0];
        paint.setShader(new RadialGradient(cx, cy, Math.max(r0 * 0.5f, 1),
                withAlpha(cMid, 90), withAlpha(cMid, 0), Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r0 * (0.34f + bass * 0.2f), paint);
        paint.setShader(null);
        paint.setStrokeWidth(1.5f);
        paint.setColor(withAlpha(cHigh, 120));
        canvas.drawCircle(cx, cy, r0 * 0.16f, paint);

        for (int i = 0; i < count; i++) {
            float a = (float) (i * 2 * Math.PI / count - Math.PI / 2);
            float len = Math.max(amps[i] * reach, 1.5f);
            float cos = (float) Math.cos(a);
            float sin = (float) Math.sin(a);
            int c = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{i * 300f / count, 0.75f, 1f})
                    : blend(cMid, cHigh, amps[i]);

            paint.setStrokeWidth(spokeW * 2.2f);
            paint.setColor(withAlpha(c, 55));
            canvas.drawLine(cx + cos * r0, cy + sin * r0, cx + cos * (r0 + len), cy + sin * (r0 + len), paint);

            paint.setStrokeWidth(spokeW);
            paint.setColor(c);
            canvas.drawLine(cx + cos * r0, cy + sin * r0, cx + cos * (r0 + len), cy + sin * (r0 + len), paint);

            if (down) {
                paint.setStrokeWidth(Math.max(spokeW * 0.6f, 1f));
                paint.setColor(withAlpha(c, centered ? 110 : 60));
                canvas.drawLine(cx + cos * (r0 - len), cy + sin * (r0 - len), cx + cos * (r0 - 3), cy + sin * (r0 - 3), paint);
            }
        }

        if (dual) {
            // the inner ring mirrors the spectrum and is a smooth ribbon, not a copy of the outer bars
            float r1 = r0 * 0.58f;
            float reach1 = reach * 0.60f;
            Path inner = new Path();
            for (int i = 0; i < count; i++) {
                float a = (float) (i * 2 * Math.PI / count - Math.PI / 2);
                float amp = amps[count - 1 - i];
                float rr = r1 + Math.max(amp * reach1, 1.2f);
                float x = cx + (float) Math.cos(a) * rr;
                float y = cy + (float) Math.sin(a) * rr;
                if (i == 0) inner.moveTo(x, y);
                else inner.lineTo(x, y);
            }
            inner.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(withAlpha(cMid, 24));
            canvas.drawPath(inner, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setShader(rainbow
                    ? new LinearGradient(cx - r1, cy - r1, cx + r1, cy + r1, rainbowStops(), null, Shader.TileMode.CLAMP)
                    : new LinearGradient(cx - r1, 0, cx + r1, 0,
                            new int[]{cLow, cMid, cHigh}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawPath(inner, paint);
            paint.setShader(null);
            paint.setStrokeWidth(0.8f);
            paint.setColor(withAlpha(cHigh, 40));
            canvas.drawCircle(cx, cy, r1, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void area(Canvas canvas, float w, float baseY, float room, int n, float step, float[] amps,
                      boolean centered, boolean down) {
        Path top = smooth(amps, n, step, baseY, room, 1f, 0);
        Path fill = new Path(top);
        if (down) {
            for (int i = n - 1; i >= 0; i--) {
                fill.lineTo(i * step + step / 2, baseY + amps[i] * room * (centered ? 1f : 0.35f));
            }
        } else {
            fill.lineTo(w, baseY);
            fill.lineTo(0, baseY);
        }
        fill.close();
        // soft glow under the filled band
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        for (int k = 0; k < 3; k++) {
            paint.setStrokeWidth(12 - k * 4);
            paint.setColor(withAlpha(cHigh, 14 + k * 12));
            canvas.drawPath(top, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(rainbow
                ? new LinearGradient(0, 0, w, 0, rainbowStops(), null, Shader.TileMode.CLAMP)
                : new LinearGradient(0, baseY - room, 0, baseY + (down ? room : 0),
                        cHigh, withAlpha(cMid, 20), Shader.TileMode.CLAMP));
        paint.setAlpha(150);
        canvas.drawPath(fill, paint);
        paint.setAlpha(255);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.4f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(cHigh);
        canvas.drawPath(top, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void lines(Canvas canvas, float baseY, float room, int n, float step, float[] amps, float[] hues,
                       boolean centered, boolean down) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        for (int k = 4; k >= 0; k--) {
            float scale = 1f - k * 0.15f;
            float off = centered ? 0 : k * room * 0.06f;
            Path p = smooth(amps, n, step, baseY, room, scale, off);
            paint.setStrokeWidth(k == 0 ? 2.6f : 1.4f);
            int col = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{120f + k * 36f, 0.75f, 1f})
                    : blend(cMid, cHigh, 1f - k * 0.2f);
            paint.setColor(withAlpha(col, 220 - k * 38));
            canvas.drawPath(p, paint);
            if (down) canvas.drawPath(mirror(p, baseY), paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void crystal(Canvas canvas, float baseY, float room, int n, float step, float[] amps,
                         float[] hues, boolean centered, boolean down) {
        int group = 3; // wider facets, like the reference
        for (int i = 0; i < n; i += group) {
            int mid = Math.min(i + group / 2, n - 1);
            float x = i * step + step * group / 2f;
            float hh = Math.max(amps[mid] * room, 2);
            int col = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{hues[mid] * 300f, 0.75f, 1f})
                    : blend(cMid, cHigh, 1 - hues[mid]);
            Path tri = new Path();
            tri.moveTo(x, baseY - hh);
            tri.lineTo(x - step * group * 0.55f, baseY);
            tri.lineTo(x + step * group * 0.55f, baseY);
            tri.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(withAlpha(col, 34));
            canvas.drawPath(tri, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4f);
            paint.setColor(withAlpha(col, 190));
            canvas.drawPath(tri, paint);
            if (down) {
                Path low = mirror(tri, baseY);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(withAlpha(col, centered ? 30 : 14));
                canvas.drawPath(low, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(withAlpha(col, centered ? 120 : 70));
                canvas.drawPath(low, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }

    /** Faceted bars: a glassy silhouette with the bars showing through, mirrored around the axis. */
    private void geometric(Canvas canvas, float w, float baseY, float room, int n, float step, float[] amps,
                           float[] hues, boolean centered, boolean down) {
        Path top = new Path();
        for (int i = 0; i < n; i++) {
            float x = i * step + step / 2;
            float y = baseY - amps[i] * room;
            if (i == 0) top.moveTo(x, y);
            else top.lineTo(x, y);
        }
        Path fill = new Path(top);
        fill.lineTo(w - step / 2, baseY);
        fill.lineTo(step / 2, baseY);
        fill.close();

        geometricHalf(canvas, w, baseY, room, n, step, amps, hues, top, fill, 1f);
        if (down) {
            canvas.save();
            canvas.scale(1f, -1f, 0f, baseY);
            geometricHalf(canvas, w, baseY, room, n, step, amps, hues, top, fill, centered ? 0.55f : 0.30f);
            canvas.restore();
        }
    }

    private void geometricHalf(Canvas canvas, float w, float baseY, float room, int n, float step, float[] amps,
                               float[] hues, Path top, Path fill, float k) {
        paint.setShader(rainbow
                ? new LinearGradient(0, 0, w, 0, rainbowStops(), null, Shader.TileMode.CLAMP)
                : new LinearGradient(0, baseY - room, 0, baseY, cHigh, withAlpha(cMid, 15), Shader.TileMode.CLAMP));
        paint.setAlpha((int) (90 * k));
        canvas.drawPath(fill, paint);
        paint.setAlpha(255);
        paint.setShader(null);

        for (int i = 0; i < n; i++) {
            float x = i * step + step / 2;
            int c = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{hues[i] * 300f, 0.75f, 1f})
                    : blend(cMid, cHigh, 1 - hues[i]);
            paint.setColor(withAlpha(c, (int) (120 * k)));
            paint.setStrokeWidth(Math.max(step * 0.28f, 1f));
            canvas.drawLine(x, baseY, x, baseY - amps[i] * room, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.2f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(withAlpha(cHigh, (int) (255 * k)));
        canvas.drawPath(top, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** Dotted envelope curves: a wave drawn with dots, not a filled field. */
    private void dotWave(Canvas canvas, float baseY, float room, int n, float step, float[] amps,
                         float[] hues, boolean centered, boolean down) {
        float r0 = Math.max(step * 0.22f, 1.1f);
        for (int k = 3; k >= 0; k--) {
            float scale = 1f - k * 0.16f;
            for (int i = 0; i < n; i++) {
                float x = i * step + step / 2;
                float t = i / (float) Math.max(n - 1, 1);
                float y = baseY - amps[i] * room * scale
                        + (float) Math.sin(t * Math.PI * 2 + k * 1.4f) * room * 0.04f * (k + 1);
                int c = rainbow
                        ? android.graphics.Color.HSVToColor(new float[]{hues[i] * 300f, 0.7f, 1f})
                        : blend(cMid, cHigh, 1 - hues[i]);
                paint.setColor(withAlpha(c, 210 - k * 45));
                canvas.drawCircle(x, y, r0 * (0.55f + 0.45f * amps[i]), paint);
                if (down) {
                    paint.setColor(withAlpha(c, (int) ((90 - k * 18) * (centered ? 1f : 0.5f))));
                    canvas.drawCircle(x, baseY + (baseY - y) * 0.45f, r0 * 0.6f, paint);
                }
            }
        }
    }

    /** Catmull-ish smooth line through the band values. */
    private Path smooth(float[] vals, int n, float step, float baseY, float room, float scale, float off) {
        Path p = new Path();
        float px = 0, py = 0;
        for (int i = 0; i < n; i++) {
            float x = i * step + step / 2;
            float y = baseY - vals[i] * room * scale + off;
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.quadTo(px, py, (px + x) / 2, (py + y) / 2);
            }
            px = x;
            py = y;
        }
        p.lineTo(px, py);
        return p;
    }

    private Path mirror(Path src, float baseY) {
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(1f, -1f, 0f, baseY);
        Path out = new Path(src);
        out.transform(m);
        return out;
    }

    private int[] rainbowStops() {
        int[] c = new int[7];
        for (int k = 0; k < 7; k++) {
            c[k] = android.graphics.Color.HSVToColor(new float[]{k * 300f / 6f, 0.8f, 1f});
        }
        return c;
    }

    /** One band value (0..1) with the palette curve, at a fractional band position. */
    private float bandAt(float pos) {
        int lo = (int) Math.floor(pos);
        int hi = Math.min(lo + 1, BANDS - 1);
        float fr = pos - lo;
        float v = clamp((smooth[lo] + (smooth[hi] - smooth[lo]) * fr) * gain, 0f, 1f);
        return shape(v, pos);
    }

    /** Three tilted orbits with planets whose size follows the spectrum. */
    /**
     * The spectrum as a closed orbit: one vertex per band, its radius the level,
     * folded by the repeat setting and coloured per band. Up/down symmetry adds
     * a mirrored copy, so the settings actually shape this style.
     */
    private void orbit(Canvas canvas, float w, float h, int n, float[] amps, float[] hues,
                       boolean down) {
        float cx = w / 2;
        float cy = h * centerY;
        float dp = getResources().getDisplayMetrics().density;
        float R = Math.min(w, h) * 0.5f - 8 * dp;

        for (int i = 0; i < BANDS; i++) {
            float pos = ((i * repeat) % BANDS) * (n - 1f) / Math.max(BANDS - 1f, 1);
            int lo = Math.min((int) pos, n - 1);
            int hi = Math.min(lo + 1, n - 1);
            float fr = pos - lo;
            orbitLevels[i] = amps[lo] + (amps[hi] - amps[lo]) * fr;
            orbitHues[i] = hues[lo] + (hues[hi] - hues[lo]) * fr;
        }
        buildOrbitPath(cx, cy, R, orbitLevels);

        if (down) {
            // mirrored over the horizon: what the up/down symmetry setting means
            canvas.save();
            canvas.scale(1f, -1f, cx, cy);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.2f);
            paint.setColor(withAlpha(cMid, 70));
            canvas.drawPath(orbitPath, paint);
            canvas.restore();
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.4f);
        paint.setColor(withAlpha(cMid, 220));
        canvas.drawPath(orbitPath, paint);

        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < BANDS; i++) {
            float th = (float) (i * 2 * Math.PI / BANDS) - (float) Math.PI / 2;
            float rr = R * (0.30f + 0.62f * orbitLevels[i]);
            int col = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{orbitHues[i] * 300f, 0.7f, 1f})
                    : blend(cLow, cHigh, orbitHues[i]);
            paint.setColor(col);
            canvas.drawCircle(cx + (float) Math.cos(th) * rr, cy + (float) Math.sin(th) * rr,
                    1.6f + 3.2f * orbitLevels[i], paint);
        }
    }

    /** The spectrum as a closed smooth contour: one vertex per band. */
    private void buildOrbitPath(float cx, float cy, float R, float[] levels) {
        orbitPath.reset();
        float prevX = 0, prevY = 0;
        for (int i = 0; i <= BANDS; i++) {
            int b = i % BANDS;
            float th = (float) (b * 2 * Math.PI / BANDS) - (float) Math.PI / 2;
            float rr = R * (0.30f + 0.62f * levels[b]);
            float x = cx + (float) Math.cos(th) * rr;
            float y = cy + (float) Math.sin(th) * rr;
            if (i == 0) {
                orbitPath.moveTo(x, y);
            } else {
                orbitPath.quadTo(prevX, prevY, (prevX + x) / 2, (prevY + y) / 2);
            }
            prevX = x;
            prevY = y;
        }
        orbitPath.close();
    }

    /** Nested closed contours, like a topographic map of the spectrum. */
    private void meridian(Canvas canvas, float w, float h, boolean centered) {
        float cx = w / 2;
        float cy = h * centerY;
        float dp = getResources().getDisplayMetrics().density;
        float R = Math.min(w, h) * 0.5f - 8 * dp;
        int count = mx.length;

        float energy = 0;
        for (int i = 0; i < BANDS; i++) energy += smooth[i];
        energy = Math.min(1f, energy / BANDS * 1.6f);

        buildMeridShaders(w);

        final int layers = 7;
        final float[] width = {3.0f, 2.2f, 1.4f, 2.3f, 1.2f, 0.9f, 0.7f};
        final int[] alpha = {245, 195, 125, 210, 115, 80, 55};
        for (int k = layers - 1; k >= 0; k--) {
            float t = k / (float) (layers - 1);
            float base = R * (0.13f + 0.63f * t);
            float reach = R * (0.21f - 0.11f * t) * (0.45f + energy * 1.6f);
            float rot = (k * 1.3f + energy * 9f) * (float) Math.PI / 180f;
            // each contour winds through its own slice of the spectrum: lobed, not circular
            float span = (5.5f + k * 1.2f) * repeat;
            float phase = k * 3.7f;
            float organic = 0.55f + energy;
            for (int i = 0; i < count; i++) {
                float th = (float) (i * 2 * Math.PI / count);
                float pos = (th / (float) (2 * Math.PI) * span + phase) % (BANDS - 1);
                float amp = bandAt(pos);
                float wobble = 0.10f * (float) Math.sin(th * 3 + k * 1.9f)
                        + 0.06f * (float) Math.sin(th * 5 - k * 1.1f);
                float rr = base * (1f + wobble * organic)
                        + (float) Math.pow(amp, 1.25f) * reach;
                float a = th - (float) Math.PI / 2 + rot;
                mx[i] = cx + (float) Math.cos(a) * rr;
                my[i] = cy + (float) Math.sin(a) * rr;
            }
            contour.reset();
            contour.moveTo((mx[0] + mx[count - 1]) / 2, (my[0] + my[count - 1]) / 2);
            for (int i = 0; i < count; i++) {
                int j = (i + 1) % count;
                contour.quadTo(mx[i], my[i], (mx[i] + mx[j]) / 2, (my[i] + my[j]) / 2);
            }
            contour.close();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width[k]);
            paint.setShader(meridShaders[k]);
            paint.setAlpha(alpha[k]);
            canvas.drawPath(contour, paint);
            if (k == 0) {
                // the core is the innermost contour itself, filled: part of the topology
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(coreGradient(cx, cy, Math.max(R * 0.34f, 1)));
                paint.setAlpha(255);
                canvas.drawPath(contour, paint);
            } else if (k == 3) {
                // one brighter arc, so the lines have a hierarchy instead of equal weight
                brightArc.reset();
                brightArc.moveTo((mx[0] + mx[count - 1]) / 2, (my[0] + my[count - 1]) / 2);
                for (int i = 0; i < count / 2; i++) {
                    int j = (i + 1) % count;
                    brightArc.quadTo(mx[i], my[i], (mx[i] + mx[j]) / 2, (my[i] + my[j]) / 2);
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(width[k] + 0.9f);
                paint.setAlpha(250);
                canvas.drawPath(brightArc, paint);
            }
            paint.setAlpha(255);
            paint.setShader(null);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    /** Amber core gradient, cached for the current size. */
    private Shader coreGradient(float cx, float cy, float r) {
        if (coreShader == null || coreR != r || coreX != cx || coreY != cy) {
            coreR = r;
            coreX = cx;
            coreY = cy;
            coreShader = new RadialGradient(cx, cy, r,
                    new int[]{0x66F59E0B, 0x33FDE047, 0x00000000},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        }
        return coreShader;
    }

    /** Horizontal amber-to-spectral gradients for the meridian contours, cached per size and palette. */
    private void buildMeridShaders(float w) {
        int key = ((cLow * 31 + cMid) * 31 + cHigh) * 2 + (rainbow ? 1 : 0);
        if (w == meridW && key == meridKey) return;
        meridW = w;
        meridKey = key;
        int amber = 0xFFF59E0B;
        int gold = 0xFFFDE047;
        for (int k = 0; k < meridShaders.length; k++) {
            int a = blend(cLow, amber, 0.30f + k * 0.08f);
            int b = blend(cMid, gold, 0.35f);
            int c = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{120f + k * 40f, 0.65f, 1f})
                    : blend(cHigh, 0xFF22D3EE, 0.25f);
            meridShaders[k] = new LinearGradient(0, 0, Math.max(w, 1), 0,
                    new int[]{a, b, c, b}, new float[]{0f, 0.35f, 0.7f, 1f},
                    Shader.TileMode.CLAMP);
        }
    }

    /**
     * Halo Ribbon: a continuous spectral ring in front, radial frequency peaks around it,
     * a soft ribbon through their tips, and a tinted layered ribbon behind everything.
     * Colours follow the frequencies, so the left/right symmetry setting shapes it too.
     */
    private void halo(Canvas canvas, float w, float h, int n, float step, float[] amps, float[] hues) {
        float dp = getResources().getDisplayMetrics().density;
        float cx = w / 2;
        float cy = h * centerY;
        float R = Math.min(w, h) * 0.5f - 8 * dp;
        float r0 = R * 0.40f;
        int count = Math.max(48, Math.min(haloTip.length, Math.round(96 * density)));

        // back: layered horizontal ribbon, tinted down so the ring stays in front
        float room = R * 0.62f;
        paint.setShader(haloRibbonGradient(w));
        for (int layer = 2; layer >= 0; layer--) {
            float scale = 1f - layer * 0.24f;
            float off = layer * room * 0.05f;
            haloTop.reset();
            float px = 0, py = 0;
            for (int i = 0; i < n; i++) {
                float x = i * step + step / 2;
                float y = cy - amps[i] * room * scale * 0.5f - off;
                if (i == 0) {
                    haloTop.moveTo(x, y);
                } else {
                    haloTop.quadTo(px, py, (px + x) / 2, (py + y) / 2);
                }
                px = x;
                py = y;
            }
            haloBand.reset();
            haloBand.addPath(haloTop);
            for (int i = n - 1; i >= 0; i--) {
                haloBand.lineTo(i * step + step / 2, cy + amps[i] * room * scale * 0.5f + off);
            }
            haloBand.close();
            paint.setAlpha(layer == 0 ? 110 : layer == 1 ? 60 : 36);
            canvas.drawPath(haloBand, paint);
        }
        paint.setAlpha(255);
        paint.setShader(null);

        // middle: radial peaks, coloured by frequency and shaped by the symmetry setting
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < count; i++) {
            float p = ((i * repeat) % count) * (n - 1f) / Math.max(count - 1, 1);
            int lo = Math.min((int) p, n - 1);
            int hi = Math.min(lo + 1, n - 1);
            float fr = p - lo;
            float amp = amps[lo] + (amps[hi] - amps[lo]) * fr;
            float hue = hues[lo] + (hues[hi] - hues[lo]) * fr;
            haloTip[i] = Math.max((float) Math.pow(amp, 1.1f) * R * 0.34f, 1.5f);
            float a = (float) (i * 2 * Math.PI / count - Math.PI / 2);
            float cos = (float) Math.cos(a);
            float sin = (float) Math.sin(a);
            int c = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{hue * 300f, 0.75f, 1f})
                    : blend(cMid, cHigh, amp);
            if (haloMode == 1) continue;
            if (haloMode == 2) continue; // lines are drawn as nested loops below
            paint.setStrokeWidth(5.5f);
            paint.setColor(withAlpha(c, 45));
            canvas.drawLine(cx + cos * (r0 + 3), cy + sin * (r0 + 3),
                    cx + cos * (r0 + haloTip[i]), cy + sin * (r0 + haloTip[i]), paint);
            paint.setStrokeWidth(2f);
            paint.setColor(c);
            canvas.drawLine(cx + cos * (r0 + 3), cy + sin * (r0 + 3),
                    cx + cos * (r0 + haloTip[i]), cy + sin * (r0 + haloTip[i]), paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);

        // the ribbon on the circle: a smooth closed band through the peak tips
        haloPath.reset();
        float pxs = 0, pys = 0;
        for (int i = 0; i < count; i++) {
            float a = (float) (i * 2 * Math.PI / count - Math.PI / 2);
            float rr = r0 + haloTip[i] + 2;
            float x = cx + (float) Math.cos(a) * rr;
            float y = cy + (float) Math.sin(a) * rr;
            if (i == 0) {
                haloPath.moveTo(x, y);
            } else {
                haloPath.quadTo(pxs, pys, (pxs + x) / 2, (pys + y) / 2);
            }
            pxs = x;
            pys = y;
        }
        haloPath.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(haloSweep(cx, cy));
        paint.setAlpha(haloMode == 1 ? 70 : 38);
        canvas.drawPath(haloPath, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(haloMode == 1 ? 2.2f : 1.6f);
        paint.setAlpha(haloMode == 1 ? 170 : 120);
        canvas.drawPath(haloPath, paint);
        paint.setAlpha(255);

        if (haloMode == 2) {
            // lines: the same idea as the LINES style, wrapped around the ring
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            for (int k = 4; k >= 0; k--) {
                float s = 1f - k * 0.17f;
                haloPath.reset();
                float qx = 0, qy = 0;
                for (int i = 0; i < count; i++) {
                    float a = (float) (i * 2 * Math.PI / count - Math.PI / 2);
                    float rr = r0 + haloTip[i] * s + 2 + k * 1.5f;
                    float x = cx + (float) Math.cos(a) * rr;
                    float y = cy + (float) Math.sin(a) * rr;
                    if (i == 0) {
                        haloPath.moveTo(x, y);
                    } else {
                        haloPath.quadTo(qx, qy, (qx + x) / 2, (qy + y) / 2);
                    }
                    qx = x;
                    qy = y;
                }
                haloPath.close();
                paint.setStrokeWidth(k == 0 ? 2.4f : 1.3f);
                paint.setAlpha(190 - k * 30);
                canvas.drawPath(haloPath, paint);
            }
            paint.setAlpha(255);
        }

        // front: the ring stays geometric, with a small nod to the bass
        float ringR = r0 * (1f + smooth[0] * 0.05f);
        paint.setStrokeWidth(10f);
        paint.setAlpha(55);
        canvas.drawCircle(cx, cy, ringR, paint);
        paint.setAlpha(255);
        paint.setStrokeWidth(4.5f);
        canvas.drawCircle(cx, cy, ringR, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
    }

    private void updateHaloColors() {
        for (int k = 0; k < haloColors.length; k++) {
            if (haloTheme == 1) {
                haloColors[k] = android.graphics.Color.HSVToColor(
                        new float[]{k * 330f / (haloColors.length - 1), 0.80f, 1f});
            } else {
                float t = k / (float) (haloColors.length - 1);
                haloColors[k] = t < 0.5f ? blend(cLow, cMid, t * 2f) : blend(cMid, cHigh, (t - 0.5f) * 2f);
            }
        }
        haloRibbonShader = null;
        haloSweepShader = null;
    }

    /** 0 - colours from the theme, 1 - the rainbow gradient. */
    public void setHaloTheme(int theme) {
        if (haloTheme == theme) return;
        haloTheme = theme;
        updateHaloColors();
        invalidate();
    }

    private int haloColor(float t) {
        float f = t * (haloColors.length - 1);
        int i = Math.min((int) f, haloColors.length - 2);
        return blend(haloColors[i], haloColors[i + 1], f - i);
    }

    private Shader haloRibbonGradient(float w) {
        if (haloRibbonShader == null || haloRibbonW != w) {
            haloRibbonW = w;
            haloRibbonShader = new LinearGradient(0, 0, Math.max(w, 1), 0, haloColors, null,
                    Shader.TileMode.CLAMP);
        }
        return haloRibbonShader;
    }

    private Shader haloSweep(float cx, float cy) {
        if (haloSweepShader == null || haloX != cx || haloY != cy) {
            haloSweepShader = new SweepGradient(cx, cy, haloColors, null);
            haloX = cx;
            haloY = cy;
        }
        return haloSweepShader;
    }

    /** Layered translucent waves: a liquid surface rather than one flat band. */
    private void liquid(Canvas canvas, float w, float baseY, float room, int n, float step, float[] amps,
                        float[] hues, boolean centered, boolean down) {
        for (int k = 2; k >= 0; k--) {
            float scale = 1f - k * 0.20f;
            float off = k * room * 0.12f;
            Path top = smooth(amps, n, step, baseY, room, scale, off);
            Path fill = new Path(top);
            fill.lineTo(w, baseY);
            fill.lineTo(0, baseY);
            fill.close();
            int col = rainbow
                    ? android.graphics.Color.HSVToColor(new float[]{180f + k * 45f, 0.65f, 1f})
                    : blend(cMid, cHigh, 0.35f + k * 0.2f);
            paint.setShader(new LinearGradient(0, baseY - room, 0, baseY,
                    withAlpha(col, 90 - k * 22), withAlpha(col, 8), Shader.TileMode.CLAMP));
            canvas.drawPath(fill, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(k == 0 ? 2.2f : 1.2f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(withAlpha(col, 200 - k * 45));
            canvas.drawPath(top, paint);
            if (down) {
                canvas.save();
                canvas.scale(1f, -1f, 0f, baseY);
                paint.setColor(withAlpha(col, (int) ((90 - k * 20) * (centered ? 1f : 0.5f))));
                canvas.drawPath(top, paint);
                canvas.restore();
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    private int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
}
