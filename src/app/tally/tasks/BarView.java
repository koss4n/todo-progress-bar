package app.tally.tasks;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** The main progress bar. The widget paints itself with the same code. */
final class BarView extends View {
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Palette p;
    private final RectF rect = new RectF();
    private float shown = -1;
    private ValueAnimator anim;

    BarView(Context c, Palette p) {
        super(c);
        this.p = p;
    }

    void set(float progress) {
        if (anim != null) anim.cancel();
        if (shown < 0 || !isLaidOut()) {
            shown = progress;
            invalidate();
            return;
        }
        anim = ValueAnimator.ofFloat(shown, progress).setDuration(350);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(a -> {
            shown = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        rect.set(0, 0, getWidth(), getHeight());
        paint(canvas, rect, Math.max(0, shown), p.track, p.accent);
    }

    static void paint(Canvas canvas, RectF r, float progress, int track, int fill) {
        float radius = r.height() / 2;
        PAINT.setColor(track);
        canvas.drawRoundRect(r, radius, radius, PAINT);
        if (progress <= 0) return;
        float w = Math.max(r.height(), r.width() * Math.min(1, progress));
        PAINT.setColor(fill);
        canvas.drawRoundRect(new RectF(r.left, r.top, r.left + w, r.bottom), radius, radius, PAINT);
    }
}
