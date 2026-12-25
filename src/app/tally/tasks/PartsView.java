package app.tally.tasks;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.function.IntConsumer;

/** The pieces of a split task. Tap a piece to finish up to there; tap the last finished one to undo it. */
final class PartsView extends View {
    private final Palette p;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;
    private int parts = 1, done;
    private float downX, downY;
    IntConsumer onSet;

    PartsView(Context c, Palette p) {
        super(c);
        this.p = p;
        dp = c.getResources().getDisplayMetrics().density;
    }

    void set(int parts, int done) {
        this.parts = parts;
        this.done = done;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float gap = (parts > 15 ? 2 : 4) * dp, h = 6 * dp;
        float w = (getWidth() - gap * (parts - 1)) / parts, top = (getHeight() - h) / 2;
        for (int i = 0; i < parts; i++) {
            float x = i * (w + gap);
            if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) x = getWidth() - x - w;
            rect.set(x, top, x + w, top + h);
            paint.setColor(i < done ? p.accent : p.track);
            canvas.drawRoundRect(rect, h / 2, h / 2, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
                int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.hypot(e.getX() - downX, e.getY() - downY) <= slop) tap(e.getX());
                return true;
            default:
                return true;
        }
    }

    private void tap(float x) {
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) x = getWidth() - x;
        int piece = Math.max(1, Math.min(parts, (int) (x / getWidth() * parts) + 1));
        if (onSet != null) onSet.accept(piece == done ? piece - 1 : piece);
    }
}
