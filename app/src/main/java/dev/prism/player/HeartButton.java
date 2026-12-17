package dev.prism.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A like heart, or a crossed-out one for dislike. Drawn, not an emoji. */
public class HeartButton extends View {

    public static final int LIKE = 0, DISLIKE = 1;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path heart = new Path();
    private final int kind;
    private boolean on;
    private int offColor = 0xFF8B95A7;
    private int onColor = 0xFFF43F5E;
    private int cutColor = 0xFF07090F;

    public HeartButton(Context c, int kind) {
        super(c);
        this.kind = kind;
    }

    public void setOn(boolean o) {
        on = o;
        invalidate();
    }

    public void setColors(int off, int onC, int cut) {
        offColor = off;
        onColor = onC;
        cutColor = cut;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        // a standard 24dp glyph, whatever box it sits in
        float r = Math.min(Math.min(getWidth(), getHeight()) * 0.30f,
                12 * getResources().getDisplayMetrics().density);

        heart.reset();
        heart.addCircle(cx - r * 0.45f, cy - r * 0.30f, r * 0.55f, Path.Direction.CW);
        heart.addCircle(cx + r * 0.45f, cy - r * 0.30f, r * 0.55f, Path.Direction.CW);
        heart.moveTo(cx - r * 0.98f, cy - r * 0.15f);
        heart.lineTo(cx + r * 0.98f, cy - r * 0.15f);
        heart.lineTo(cx, cy + r * 0.95f);
        heart.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on ? onColor : offColor);
        canvas.drawPath(heart, paint);

        if (kind == DISLIKE) {
            // a cracked heart reads better than a crossed-out one
            paint.setColor(cutColor);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.18f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            Path crack = new Path();
            crack.moveTo(cx + r * 0.05f, cy - r * 0.75f);
            crack.lineTo(cx - r * 0.18f, cy - r * 0.20f);
            crack.lineTo(cx + r * 0.15f, cy + r * 0.10f);
            crack.lineTo(cx - r * 0.10f, cy + r * 0.55f);
            crack.lineTo(cx + r * 0.02f, cy + r * 0.95f);
            canvas.drawPath(crack, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
