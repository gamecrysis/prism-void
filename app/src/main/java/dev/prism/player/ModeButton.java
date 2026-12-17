package dev.prism.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Shuffle and repeat, drawn as shapes with their state. */
public class ModeButton extends View {

    public static final int SHUFFLE = 0, REPEAT = 1;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final int kind;
    private boolean on;
    private int repeatMode;
    private int offColor = 0xFF8B95A7;
    private int onColor = 0xFF3BC9F5;

    public ModeButton(Context c, int kind) {
        super(c);
        this.kind = kind;
    }

    public void setColors(int off, int onC) {
        offColor = off;
        onColor = onC;
        invalidate();
    }

    public void setOn(boolean o) {
        on = o;
        invalidate();
    }

    public void setRepeat(int mode) {
        repeatMode = mode;
        on = mode != 0;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(Math.min(getWidth(), getHeight()) * 0.30f,
                11 * getResources().getDisplayMetrics().density);
        paint.setColor(on ? onColor : offColor);
        paint.setStrokeWidth(2.4f);
        paint.setStrokeCap(Paint.Cap.ROUND);

        if (kind == SHUFFLE) {
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(cx - r, cy + r * 0.55f, cx + r * 0.7f, cy - r * 0.55f, paint);
            canvas.drawLine(cx - r, cy - r * 0.55f, cx + r * 0.7f, cy + r * 0.55f, paint);
            paint.setStyle(Paint.Style.FILL);
            arrow(canvas, cx + r * 0.85f, cy - r * 0.55f, r * 0.5f, -1);
            arrow(canvas, cx + r * 0.85f, cy + r * 0.55f, r * 0.5f, 1);
            return;
        }

        paint.setStyle(Paint.Style.STROKE);
        rect.set(cx - r, cy - r * 0.62f, cx + r, cy + r * 0.62f);
        canvas.drawRoundRect(rect, r * 0.45f, r * 0.45f, paint);
        paint.setStyle(Paint.Style.FILL);
        arrow(canvas, cx + r * 0.45f, cy - r * 0.62f, r * 0.42f, 0);
        if (repeatMode == 2) {
            paint.setStrokeWidth(1f);
            paint.setTextSize(r * 0.95f);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("1", cx, cy + r * 0.32f, paint);
        }
    }

    /** dy: -1 up, 1 down, 0 flat right. */
    private void arrow(Canvas canvas, float x, float y, float size, int dy) {
        path.reset();
        if (dy == 0) {
            path.moveTo(x + size, y);
            path.lineTo(x - size * 0.3f, y - size * 0.6f);
            path.lineTo(x - size * 0.3f, y + size * 0.6f);
        } else if (dy < 0) {
            path.moveTo(x + size * 0.3f, y - size);
            path.lineTo(x - size * 0.2f, y + size * 0.2f);
            path.lineTo(x + size, y - size * 0.1f);
        } else {
            path.moveTo(x + size * 0.3f, y + size);
            path.lineTo(x - size * 0.2f, y - size * 0.2f);
            path.lineTo(x + size, y + size * 0.1f);
        }
        path.close();
        canvas.drawPath(path, paint);
    }
}
