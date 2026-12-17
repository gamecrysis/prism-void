package dev.prism.player;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Lays children out left to right, wrapping to a new line when they don't fit. */
public class FlowLayout extends ViewGroup {

    private final int gap;

    public FlowLayout(Context c, int gapPx) {
        super(c);
        gap = gapPx;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int lineW = 0, lineH = 0, totalH = 0, maxW = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            measureChild(child, widthSpec, heightSpec);
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            if (lineW > 0 && lineW + gap + cw > width) {
                totalH += lineH + gap;
                maxW = Math.max(maxW, lineW);
                lineW = 0;
                lineH = 0;
            }
            lineW += (lineW > 0 ? gap : 0) + cw;
            lineH = Math.max(lineH, ch);
        }
        totalH += lineH;
        maxW = Math.max(maxW, lineW);
        setMeasuredDimension(Math.min(width, Math.max(maxW, getSuggestedMinimumWidth())), totalH);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l;
        int x = 0, y = 0, lineH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();
            if (x > 0 && x + gap + cw > width) {
                x = 0;
                y += lineH + gap;
                lineH = 0;
            }
            if (x > 0) x += gap;
            child.layout(x, y, x + cw, y + ch);
            x += cw;
            lineH = Math.max(lineH, ch);
        }
    }
}
