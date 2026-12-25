package app.tally.tasks;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.accessibility.AccessibilityManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The day view: the progress bar, the tasks, and the panels that open on top of it. */
public class MainActivity extends Activity {
    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH);
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    Store store;
    Ui ui;
    private FrameLayout root;
    private LinearLayout main, list, bottom;
    private ScrollView scroll;
    private TextView dayTitle, daySub, percent, count, effort;
    private View progressBlock, prev, next, empty;
    private BarView bar;
    private Sheet sheet;
    private View snack;
    private final Runnable hideSnack = this::dropSnack;
    private LocalDate shown, knownToday;
    private boolean rebuildLater;
    private final int[] inset = new int[5]; // left, top, right, bottom, keyboard

    private final BroadcastReceiver ticks = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) { checkDate(); }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = Store.get(this);
        store.onSave = hideSnack;
        shown = knownToday = Store.today();
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
        if (Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
        root = new FrameLayout(this);
        root.setOnApplyWindowInsetsListener((v, i) -> {
            readInsets(i);
            applyInsets();
            return i;
        });
        setContentView(root);
        build();
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(ticks, f); // System broadcasts only.
        checkDate();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(ticks);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        root.removeCallbacks(hideSnack);
        if (store.onSave == hideSnack) store.onSave = null;
        super.onDestroy();
    }

    /** Moves on to the new day when the date changed while the app was open or in the background. */
    private void checkDate() {
        LocalDate now = Store.today();
        if (now.equals(knownToday)) return;
        knownToday = now;
        shown = now;
        store.todayTasks();
        if (sheet instanceof TaskSheet && ((TaskSheet) sheet).isNew()) sheet.reload();
        else removeSheet();
        showTasks(false);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        // An open panel may hold unsaved input, so wait for it to close.
        if (sheet == null) build();
        else rebuildLater = true;
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (sheet != null) sheet.close();
        else if (!isToday()) go(Store.today());
        else super.onBackPressed();
    }

    // ---- screen ----

    private void build() {
        rebuildLater = false;
        ui = new Ui(this, Palette.current(this, store));
        Palette p = ui.p;
        getWindow().setBackgroundDrawable(new ColorDrawable(p.bg));
        styleBars(!p.dark);
        int at = scroll == null ? 0 : scroll.getScrollY();
        root.removeAllViews();
        snack = null;
        sheet = null;

        main = ui.column();
        LinearLayout head = ui.row();
        head.setPadding(ui.dp(24), ui.dp(12), ui.dp(12), ui.dp(4));
        LinearLayout names = ui.column();
        dayTitle = ui.oneLine(ui.text("", 24, p.text, Ui.MEDIUM));
        ui.heading(dayTitle);
        daySub = ui.note("");
        daySub.setMaxLines(2);
        names.addView(dayTitle);
        names.addView(daySub, ui.wide(1));
        head.addView(names, ui.fill());
        int s = ui.dp(48);
        prev = ui.icon(R.drawable.ic_prev, p.text, "Earlier day", () -> go(store.before(shown)));
        next = ui.icon(R.drawable.ic_next, p.text, "Later day", () -> go(store.after(shown)));
        head.addView(prev, ui.lp(s, s));
        head.addView(next, ui.lp(s, s));
        head.addView(ui.icon(R.drawable.ic_options, p.text, "Options", () -> show(new OptionsSheet(this))), ui.lp(s, s));
        main.addView(head);

        progressBlock = progress();
        LinearLayout inside = ui.column();
        // On a short screen the progress scrolls along to leave room for the tasks.
        boolean low = getResources().getConfiguration().screenHeightDp < 480;
        (low ? inside : main).addView(progressBlock);

        list = ui.column();
        list.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(24));
        inside.addView(list);
        empty = emptyText();
        inside.addView(empty);
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(inside);
        main.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1));

        bottom = ui.row();
        bottom.setPadding(ui.dp(12), ui.dp(8), ui.dp(24), ui.dp(12));
        main.addView(bottom);

        root.addView(new Ui.Centered(this, main, ui.dp(640)), new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        applyInsets();
        showTasks(false);
        scroll.post(() -> scroll.scrollTo(0, at));
    }

    private View progress() {
        Palette p = ui.p;
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(16));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.BOTTOM);
        percent = ui.text("", 60, p.text, Ui.LIGHT);
        percent.setIncludeFontPadding(false);
        percent.setFontFeatureSettings("tnum");
        percent.setLetterSpacing(-.03f);
        row.addView(percent, ui.fill());
        LinearLayout side = ui.column();
        count = ui.text("", 15, p.text, Ui.MEDIUM);
        count.setGravity(Gravity.END);
        effort = ui.note("");
        effort.setGravity(Gravity.END);
        side.addView(count);
        side.addView(effort, ui.wide(1));
        side.setPadding(0, 0, 0, ui.dp(9));
        row.addView(side);
        box.addView(row);
        bar = new BarView(this, p);
        LinearLayout.LayoutParams l = ui.lp(Ui.MATCH, ui.dp(14));
        l.topMargin = ui.dp(6);
        box.addView(bar, l);
        return box;
    }

    private View emptyText() {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(24), ui.dp(28), ui.dp(24), ui.dp(24));
        box.addView(ui.text("No tasks yet", 18, ui.p.text, Ui.MEDIUM));
        box.addView(ui.text("Add one below, or open Saved to bring in a favourite or a whole day.",
                15, ui.p.sub, Ui.REGULAR), ui.wide(4));
        return box;
    }

    private void go(LocalDate date) {
        if (date == null) return;
        shown = date;
        dropSnack();
        showTasks(false);
        scroll.scrollTo(0, 0);
    }

    boolean isToday() { return shown.equals(Store.today()); }

    List<Task> visibleTasks() { return store.tasksOn(shown); }

    void edit(Task t) { show(new TaskSheet(this, t)); }

    /** Brings everything on the day view up to date with the stored tasks. */
    void showTasks(boolean toEnd) {
        List<Task> tasks = visibleTasks();
        LocalDate now = Store.today();
        boolean today = shown.equals(now);
        dayTitle.setText(today ? "Today" : shown.equals(now.minusDays(1)) ? "Yesterday" : WEEKDAY.format(shown));
        daySub.setText((today || shown.equals(now.minusDays(1)) ? FULL : SHORT).format(shown));
        arrow(prev, store.before(shown) != null);
        arrow(next, store.after(shown) != null);

        double total = Calc.total(tasks);
        percent.setText(Calc.percent(tasks) + "%");
        count.setText(Calc.doneCount(tasks) + " of " + tasks.size() + " done");
        count.setVisibility(tasks.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        effort.setVisibility(count.getVisibility());
        effort.setText(Calc.format(Calc.finished(tasks)) + " of " + Calc.format(total) + " effort");
        bar.set((float) Calc.progress(tasks));
        bar.setContentDescription(Calc.percent(tasks) + " percent finished");

        empty.setVisibility(tasks.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(tasks.isEmpty() ? View.GONE : View.VISIBLE);
        while (list.getChildCount() > tasks.size()) list.removeViewAt(list.getChildCount() - 1);
        for (int i = 0; i < tasks.size(); i++) {
            if (i >= list.getChildCount()) list.addView(new RowView(this));
            ((RowView) list.getChildAt(i)).bind(tasks.get(i), total);
        }

        bottom.removeAllViews();
        TextView saved = ui.quiet("Saved", ui.p.text, () -> show(new SavedSheet(this)));
        android.graphics.drawable.Drawable d = getDrawable(R.drawable.ic_saved).mutate();
        d.setTint(ui.p.text);
        saved.setCompoundDrawablesRelativeWithIntrinsicBounds(d, null, null, null);
        saved.setCompoundDrawablePadding(ui.dp(8));
        bottom.addView(saved);
        TextView action = today ? ui.primary("Add task", this::add) : ui.soft("Back to today", () -> go(Store.today()));
        LinearLayout.LayoutParams l = ui.fill();
        l.setMarginStart(ui.dp(12));
        bottom.addView(action, l);

        if (toEnd) scroll.post(() -> scroll.smoothScrollTo(0, scroll.getChildAt(0).getHeight()));
    }

    private void arrow(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1 : .25f);
    }

    private void add() {
        TaskSheet s = new TaskSheet(this, null);
        show(s);
        s.focusTitle();
    }

    /** New colours, with the options panel staying where it was. */
    void restyle() {
        int at = sheet == null ? 0 : sheet.scroll.getScrollY();
        build();
        show(new OptionsSheet(this), false);
        Sheet s = sheet;
        s.scroll.post(() -> s.scroll.scrollTo(0, at));
    }

    // ---- panels ----

    void show(Sheet s) { show(s, sheet == null); }

    private void show(Sheet s, boolean animate) {
        removeSheet();
        sheet = s;
        root.addView(s, 1, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        s.insets(inset[0], inset[1], inset[2], inset[3], inset[4]);
        main.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        s.open(animate);
        if (s instanceof GroupSheet) ((GroupSheet) s).focusName();
    }

    private void removeSheet() {
        if (sheet == null) return;
        root.removeView(sheet);
        sheet = null;
        main.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    void sheetClosing(Sheet s) {
        if (sheet == s) sheet = null;
        main.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    void sheetClosed(Sheet s) {
        root.removeView(s);
        if (rebuildLater && sheet == null) build();
    }

    void showKeyboard(EditText e) {
        e.requestFocus();
        e.postDelayed(() -> {
            if (e.isAttachedToWindow()) getSystemService(InputMethodManager.class).showSoftInput(e, 0);
        }, 120);
    }

    void hideKeyboard() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
    }

    /** A short message with an Undo that puts back {@code before}. */
    void snack(String message, String before) {
        dropSnack();
        Palette p = ui.p;
        LinearLayout box = ui.row();
        box.setBackground(ui.shape(p.text, 16));
        box.setPadding(ui.dp(20), ui.dp(4), ui.dp(6), ui.dp(4));
        box.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(ui.text(message, 15, p.bg, Ui.REGULAR), ui.fill());
        box.addView(ui.quiet("Undo", Palette.mix(p.bg, p.accent, p.dark ? 0 : .25f), () -> {
            store.restore(before);
            showTasks(false);
            if (sheet != null) sheet.reload();
        }));
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.min(ui.dp(480), root.getWidth() - ui.dp(32)),
                Ui.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        l.bottomMargin = Math.max(inset[3], inset[4]) + ui.dp(84);
        root.addView(box, l);
        snack = box;
        int time = 5000;
        if (Build.VERSION.SDK_INT >= 29)
            time = getSystemService(AccessibilityManager.class).getRecommendedTimeoutMillis(time,
                    AccessibilityManager.FLAG_CONTENT_TEXT | AccessibilityManager.FLAG_CONTENT_CONTROLS);
        root.postDelayed(hideSnack, time);
    }

    private void dropSnack() {
        root.removeCallbacks(hideSnack);
        if (snack != null) root.removeView(snack);
        snack = null;
    }

    // ---- system bars ----

    @SuppressWarnings("deprecation")
    private void styleBars(boolean light) {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            int bits = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (c != null) c.setSystemBarsAppearance(light ? bits : 0, bits);
        } else {
            root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | (light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        }
    }

    @SuppressWarnings("deprecation")
    private void readInsets(WindowInsets i) {
        if (Build.VERSION.SDK_INT >= 30) {
            Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            set(s.left, s.top, s.right, s.bottom, i.getInsets(WindowInsets.Type.ime()).bottom);
        } else {
            int all = i.getSystemWindowInsetBottom(), stable = i.getStableInsetBottom();
            set(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(),
                    stable, all > stable ? all : 0);
        }
    }

    private void set(int... v) { System.arraycopy(v, 0, inset, 0, 5); }

    private void applyInsets() {
        main.setPadding(inset[0], inset[1], inset[2], inset[3]);
        if (sheet != null) sheet.insets(inset[0], inset[1], inset[2], inset[3], inset[4]);
    }
}
