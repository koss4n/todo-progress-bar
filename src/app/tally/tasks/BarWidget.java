package app.tally.tasks;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.time.ZoneId;
import java.util.List;

/** The home screen widget: the same progress bar as in the app. */
public class BarWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { draw(c, m, ids); }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        draw(c, m, new int[]{id});
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return; // Devices without widget support.
        int[] ids = m.getAppWidgetIds(new ComponentName(c, BarWidget.class));
        if (ids != null && ids.length > 0) draw(c, m, ids);
    }

    private static void draw(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, views(c, m.getAppWidgetOptions(id)));
        scheduleMidnight(c);
    }

    static RemoteViews views(Context c, Bundle options) {
        Store s = Store.get(c);
        List<Task> tasks = s.todayTasks();
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        int percent = Calc.percent(tasks);
        String label = tasks.isEmpty() ? "No tasks today" : Calc.doneCount(tasks) + " of " + tasks.size() + " done";
        v.setTextViewText(R.id.percent, percent + "%");
        v.setTextViewText(R.id.label, label);
        v.setContentDescription(R.id.root, percent + "% of today finished. " + label);

        int widthDp = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        if (widthDp <= 0) widthDp = 250;
        float progress = (float) Calc.progress(tasks);
        if (s.mode == Store.MODE_SYSTEM && Build.VERSION.SDK_INT >= 31) {
            // Hand over both versions so the widget switches together with the phone.
            Palette day = Palette.of(s.palette, false, false), night = Palette.of(s.palette, true, false);
            v.setColorInt(R.id.bg, "setColorFilter", day.surface, night.surface);
            v.setColorInt(R.id.percent, "setTextColor", day.text, night.text);
            v.setColorInt(R.id.label, "setTextColor", day.sub, night.sub);
            v.setIcon(R.id.bar, "setImageIcon", Icon.createWithBitmap(bar(c, widthDp, progress, day)),
                    Icon.createWithBitmap(bar(c, widthDp, progress, night)));
        } else {
            Palette p = Palette.current(c, s);
            v.setInt(R.id.bg, "setColorFilter", p.surface);
            v.setTextColor(R.id.percent, p.text);
            v.setTextColor(R.id.label, p.sub);
            v.setImageViewBitmap(R.id.bar, bar(c, widthDp, progress, p));
        }
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }

    private static Bitmap bar(Context c, int widthDp, float progress, Palette p) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.round(Math.max(60, Math.min(700, widthDp - 36)) * d), h = Math.round(10 * d);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        BarView.paint(new Canvas(b), new RectF(0, 0, w, h), progress, p.track, p.accent);
        return b;
    }

    private static void scheduleMidnight(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long at = Store.today().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 2000;
        // Does not wake the phone: the widget is redrawn as soon as someone can see it.
        am.set(AlarmManager.RTC, at, PendingIntent.getBroadcast(c, 0, new Intent(c, DayReceiver.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }
}
