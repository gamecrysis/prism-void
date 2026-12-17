package dev.prism.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Transport controls drawn as shapes: no font glyphs, no emoji. */
public class TransportButton extends View {

    public static final int PREV = 0, TOGGLE = 1, NEXT = 2;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int kind = TOGGLE;
    private boolean playing;
    private int color = 0xFFF2F5FA;
    private int discColor = 0xFF3BC9F5;
    private int glyphOnDisc = 0xFF0B0F18;

    public TransportButton(Context c, int kind) {
        super(c);
        this.kind = kind;
    }

    public void setPlaying(boolean p) {
        playing = p;
        invalidate();
    }

    public boolean isPlaying() {
        return playing;
    }

    public void setColors(int fg, int disc, int onDisc) {
        color = fg;
        discColor = disc;
        glyphOnDisc = onDisc;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float d = Math.min(getWidth(), getHeight());
        paint.setStyle(Paint.Style.FILL);

        if (kind == TOGGLE) {
            paint.setColor(discColor);
            canvas.drawCircle(cx, cy, d / 2f, paint);
            paint.setColor(glyphOnDisc);
            if (playing) {
                float barW = d * 0.11f;
                float barH = d * 0.36f;
                float gap = d * 0.10f;
                rect.set(cx - gap / 2 - barW, cy - barH / 2, cx - gap / 2, cy + barH / 2);
                canvas.drawRoundRect(rect, barW / 2.5f, barW / 2.5f, paint);
                rect.set(cx + gap / 2, cy - barH / 2, cx + gap / 2 + barW, cy + barH / 2);
                canvas.drawRoundRect(rect, barW / 2.5f, barW / 2.5f, paint);
            } else {
                // a triangle's centroid sits right of its box, so nudge it left to look centred
                path.reset();
                path.moveTo(cx - d * 0.14f, cy - d * 0.22f);
                path.lineTo(cx + d * 0.20f, cy);
                path.lineTo(cx - d * 0.14f, cy + d * 0.22f);
                path.close();
                canvas.drawPath(path, paint);
            }
            return;
        }

        paint.setColor(color);
        int dir = kind == NEXT ? 1 : -1;
        path.reset();
        path.moveTo(cx - d * 0.19f * dir, cy - d * 0.18f);
        path.lineTo(cx + d * 0.10f * dir, cy);
        path.lineTo(cx - d * 0.19f * dir, cy + d * 0.18f);
        path.close();
        canvas.drawPath(path, paint);
        rect.set(dir > 0 ? cx + d * 0.10f : cx - d * 0.18f, cy - d * 0.18f,
                dir > 0 ? cx + d * 0.18f : cx - d * 0.10f, cy + d * 0.18f);
        canvas.drawRoundRect(rect, d * 0.03f, d * 0.03f, paint);
    }
}
