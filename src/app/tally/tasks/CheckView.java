package app.tally.tasks;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** A round checkbox. For split tasks the ring fills up piece by piece. */
final class CheckView extends View {
    private final Palette p;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Path tick = new Path();
    private final float dp;
    private float fraction;

    CheckView(Context c, Palette p) {
        super(c);
        this.p = p;
        dp = c.getResources().getDisplayMetrics().density;
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    void set(double f) {
        fraction = (float) f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = 12 * dp;
        oval.set(cx - r, cy - r, cx + r, cy + r);
        paint.setStrokeWidth(2.2f * dp);
        if (fraction >= 1) {
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setColor(p.accent);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(p.onAccent);
            tick.rewind();
            tick.moveTo(cx - 5 * dp, cy + .4f * dp);
            tick.lineTo(cx - 1.4f * dp, cy + 4 * dp);
            tick.lineTo(cx + 5.4f * dp, cy - 3.8f * dp);
            canvas.drawPath(tick, paint);
            return;
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Palette.mix(p.track, p.sub, .55f));
        canvas.drawCircle(cx, cy, r, paint);
        if (fraction > 0) {
            paint.setColor(p.accent);
            canvas.drawArc(oval, -90, 360 * fraction, false, paint);
        }
    }
}
