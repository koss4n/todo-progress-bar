package app.tally.tasks;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Theme, colours and the few other settings. */
final class OptionsSheet extends Sheet {
    OptionsSheet(MainActivity a) {
        super(a, "Options");
        content.addView(ui.heading("Theme"), ui.wide(4));
        content.addView(ui.choices(new String[]{"System", "Light", "Dark", "Black"}, store.mode, i -> {
            store.mode = i;
            store.save();
            a.restyle();
        }), ui.wide(10));

        content.addView(ui.heading("Colour"), ui.wide(24));
        for (int line = 0; line < 2; line++) {
            LinearLayout row = ui.row();
            for (int i = line * 3; i < line * 3 + 3; i++) row.addView(swatch(i), ui.fill());
            content.addView(row, ui.wide(line == 0 ? 8 : 0));
        }

        content.addView(ui.toggle("Move unfinished tasks to the next day",
                "Parts you have finished come along", store.carryOver, (v, on) -> {
                    store.carryOver = on;
                    store.save();
                }), ui.wide(20));

        AppWidgetManager m = AppWidgetManager.getInstance(a);
        if (m != null && m.isRequestPinAppWidgetSupported()) {
            content.addView(ui.soft("Add progress bar to home screen", () ->
                    m.requestPinAppWidget(new ComponentName(a, BarWidget.class), null, null)), ui.wide(18));
        } else {
            content.addView(ui.note("To put the progress bar on your home screen, hold an empty spot there and choose Widgets."), ui.wide(18));
        }
    }

    private View swatch(int i) {
        boolean on = i == store.palette;
        LinearLayout box = ui.column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(0, ui.dp(8), 0, ui.dp(8));
        box.setBackground(ui.ripple(null, 14));
        int color = p.dark ? Palette.DARK[i] : Palette.LIGHT[i];
        View dot = new View(a);
        GradientDrawable fill = new GradientDrawable();
        fill.setShape(GradientDrawable.OVAL);
        fill.setColor(color);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(ui.dp(2), on ? color : 0);
        android.graphics.drawable.LayerDrawable d = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{ring, fill});
        d.setLayerInset(1, ui.dp(5), ui.dp(5), ui.dp(5), ui.dp(5));
        dot.setBackground(d);
        box.addView(dot, ui.lp(ui.dp(44), ui.dp(44)));
        TextView t = ui.text(Palette.NAMES[i], 14, on ? p.text : p.sub, on ? Ui.MEDIUM : Ui.REGULAR);
        t.setGravity(Gravity.CENTER);
        box.addView(t, ui.wide(4));
        ui.button(box, Palette.NAMES[i], () -> {
            store.palette = i;
            store.save();
            a.restyle();
        });
        ui.role(box, android.widget.RadioButton.class.getName());
        box.setSelected(on);
        return box;
    }
}
