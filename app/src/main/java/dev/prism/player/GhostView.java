package dev.prism.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** A big fading symbol for a gesture, drawn as shapes like the transport buttons (no emoji). */
public class GhostView extends View {

    public static final int PLAY = 0, PAUSE = 1, NEXT = 2, PREV = 3, LIKE = 4;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int kind = PLAY;
    private int color = 0xFFF2F5FA;

    public GhostView(Context c) {
        super(c);
        setAlpha(0f);
    }

    public void setColor(int c) {
        color = c;
        invalidate();
    }

    /** Shows the symbol once and fades it out. */
    public void flash(int k) {
        kind = k;
        animate().cancel();
        setAlpha(0f);
        setScaleX(0.8f);
        setScaleY(0.8f);
        animate().alpha(0.85f).scaleX(1f).scaleY(1f).setDuration(120)
                .withEndAction(() -> animate().alpha(0f).setDuration(350).start())
                .start();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float d = Math.min(getWidth(), getHeight()) * 0.30f;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);

        if (kind == PAUSE) {
            float barW = d * 0.22f, barH = d * 0.72f, gap = d * 0.20f;
            rect.set(cx - gap / 2 - barW, cy - barH / 2, cx - gap / 2, cy + barH / 2);
            canvas.drawRoundRect(rect, barW / 2.5f, barW / 2.5f, paint);
            rect.set(cx + gap / 2, cy - barH / 2, cx + gap / 2 + barW, cy + barH / 2);
            canvas.drawRoundRect(rect, barW / 2.5f, barW / 2.5f, paint);
        } else if (kind == PLAY) {
            path.reset();
            path.moveTo(cx - d * 0.28f, cy - d * 0.44f);
            path.lineTo(cx + d * 0.40f, cy);
            path.lineTo(cx - d * 0.28f, cy + d * 0.44f);
            path.close();
            canvas.drawPath(path, paint);
        } else if (kind == NEXT || kind == PREV) {
            int dir = kind == NEXT ? 1 : -1;
            path.reset();
            path.moveTo(cx - d * 0.38f * dir, cy - d * 0.36f);
            path.lineTo(cx + d * 0.20f * dir, cy);
            path.lineTo(cx - d * 0.38f * dir, cy + d * 0.36f);
            path.close();
            canvas.drawPath(path, paint);
            rect.set(dir > 0 ? cx + d * 0.20f : cx - d * 0.36f, cy - d * 0.36f,
                    dir > 0 ? cx + d * 0.36f : cx - d * 0.20f, cy + d * 0.36f);
            canvas.drawRoundRect(rect, d * 0.06f, d * 0.06f, paint);
        } else {
            // heart: the same shape as the like button
            float r = d * 0.5f;
            path.reset();
            path.moveTo(cx, cy + r * 0.85f);
            path.cubicTo(cx - r * 1.5f, cy - r * 0.2f, cx - r * 0.8f, cy - r * 1.1f, cx, cy - r * 0.35f);
            path.cubicTo(cx + r * 0.8f, cy - r * 1.1f, cx + r * 1.5f, cy - r * 0.2f, cx, cy + r * 0.85f);
            path.close();
            canvas.drawPath(path, paint);
        }
    }
}
