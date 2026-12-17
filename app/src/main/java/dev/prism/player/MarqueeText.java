package dev.prism.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** One line of text that scrolls forever when it's too long, instead of jumping back. */
public class MarqueeText extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String text = "";
    private float offset = 0f;
    private long last = 0L;
    private final float speed = 1.1f; // font sizes per second

    public MarqueeText(Context c) {
        super(c);
        paint.setColor(0xFFEDF2FA);
    }

    public void setText(String t) {
        String v = t == null ? "" : t;
        if (!v.equals(text)) {
            text = v;
            offset = 0f;
            last = 0L;
            invalidate();
        }
    }

    public void setTextSizeSp(float sp) {
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        invalidate();
    }

    public void setTextColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        if (w <= 0 || text.isEmpty()) return;
        float textW = paint.measureText(text);
        float baseline = (getHeight() - paint.descent() - paint.ascent()) / 2f;

        if (textW <= w) {
            canvas.drawText(text, 0, baseline, paint);
            return;
        }

        float gap = paint.getTextSize() * 2f;
        float cycle = textW + gap;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0 : Math.min((now - last) / 1000f, 0.1f);
        last = now;
        offset = (offset + dt * paint.getTextSize() * speed) % cycle;

        float x = -offset;
        while (x < w) {
            canvas.drawText(text, x, baseline, paint);
            x += cycle;
        }
        if (isShown()) postInvalidateOnAnimation();
    }
}
