package app.tally.tasks;

import static org.junit.Assert.*;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

import java.io.*;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {35, 26}, qualifiers = "w392dp-h850dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class TallyTest {
    static final LocalDate D = LocalDate.of(2026, 12, 24);
    Context c;
    Store s;

    @Before public void up() {
        Locale.setDefault(Locale.US);
        c = RuntimeEnvironment.getApplication();
        Store.clock = () -> D;
        Store.forget();
        s = Store.get(c);
    }

    Task add(String t, double w, int parts, int done) {
        Task x = new Task(t, w, parts); x.done = done; s.todayTasks().add(x); s.save(); return x;
    }

    // ---- logic ----

    @Test public void percentAndEffortEntryGiveTheSameProgress() {
        List<Task> byEffort = Arrays.asList(new Task("a", 10, 1), new Task("b", 30, 1), new Task("c", 40, 5));
        List<Task> byPercent = new ArrayList<>();
        byPercent.add(new Task("a", Calc.weightFor(37, 0), 1));                 // first: 10
        byPercent.add(new Task("b", Calc.weightFor(75, 10), 1));                // 30 of 40
        byPercent.add(new Task("c", Calc.weightFor(50, 40), 5));                // 40 of 80
        for (int[] d : new int[][]{{0,0,0},{1,0,0},{1,0,3},{0,1,2},{1,1,4},{1,1,5}}) {
            for (int i = 0; i < 3; i++) { byEffort.get(i).done = d[i]; byPercent.get(i).done = d[i]; }
            assertEquals(Calc.progress(byEffort), Calc.progress(byPercent), 1e-12);
            assertEquals(Calc.percent(byEffort), Calc.percent(byPercent));
        }
    }

    @Test public void conversionRoundTrips() {
        for (double others : new double[]{0.3, 10, 77, 5000})
            for (int p = 1; p <= 99; p++) assertEquals(p, Calc.share(Calc.weightFor(p, others), others), 1e-9);
        assertEquals(10, Calc.weightFor(80, 0), 0);
    }

    @Test public void partsCountAndHundredOnlyWhenFinished() {
        Task a = new Task("a", 10, 5), b = new Task("b", 10, 1);
        a.done = 3;
        assertEquals(30, Calc.percent(Arrays.asList(a, b)));
        List<Task> l = new ArrayList<>();
        Task big = new Task("x", 10000, 1), tiny = new Task("y", .1, 1); big.done = 1;
        l.add(big); l.add(tiny);
        assertEquals(99, Calc.percent(l)); tiny.done = 1; assertEquals(100, Calc.percent(l));
        assertEquals(0, Calc.percent(new ArrayList<>()));
        l.clear();
        for (int i = 0; i < 100; i++) { Task t = new Task("t" + i, 1, 1); t.done = i < 29 ? 1 : 0; l.add(t); }
        assertEquals(29, Calc.percent(l));
    }

    @Test public void changingPartsKeepsProgress() {
        Task t = new Task("a", 1, 5); t.done = 5; t.setParts(3); assertEquals(3, t.done);
        t.done = 2; t.setParts(2); assertEquals(1, t.done); t.setParts(9); assertEquals(1, t.done);
        Task one = new Task("a", 1, 1); one.setParts(4); assertEquals(0, one.done);
    }

    @Test public void newDayBringsDailyGroupsAndUnfinishedTasks() {
        add("Gym", 10, 1, 0); add("Read", 5, 5, 3); add("Done thing", 5, 1, 1);
        Group g = s.saveGroup("Weekday", s.todayTasks(), true);
        g.tasks.remove(1); g.tasks.remove(1); // only Gym
        s.saveGroup("Other", Arrays.asList(new Task("gym", 3, 1), new Task("Walk", 4, 1)), true);
        s.saveGroup("Manual", Arrays.asList(new Task("Never", 3, 1)), false);
        s.save();
        Store.clock = () -> D.plusDays(3);
        List<Task> l = s.todayTasks();
        List<String> names = new ArrayList<>(); for (Task t : l) names.add(t.title);
        assertEquals(Arrays.asList("Read", "Gym", "Walk"), names);
        assertEquals(3, l.get(0).done);
        assertEquals(0, l.get(1).done);
        assertEquals(3, s.tasksOn(D).size());
        assertEquals(D, s.before(D.plusDays(3))); assertEquals(D.plusDays(3), s.after(D));
        l.clear(); s.save(); Store.forget(); s = Store.get(c);
        assertEquals("a day is only set up once", 0, s.todayTasks().size());
        Store.clock = () -> D; assertEquals(3, s.todayTasks().size());
    }

    @Test public void carryOverCanBeTurnedOff() {
        add("Left", 1, 1, 0); s.carryOver = false; Store.clock = () -> D.plusDays(1);
        assertEquals(0, s.todayTasks().size());
    }

    @Test public void survivesRestartAndBadFile() throws Exception {
        add("Åka hem \"nu\" 🎄", 12.5, 5, 2); s.setFavourite(s.todayTasks().get(0), true);
        s.saveGroup("G", s.todayTasks(), true); s.palette = 3; s.mode = 2; s.save();
        String before = s.snapshot(); Store.forget(); s = Store.get(c);
        assertEquals(before, s.snapshot());
        File f = new File(c.getFilesDir(), "tally.json");
        try (FileWriter w = new FileWriter(f)) { w.write("{broken"); }
        Store.forget(); s = Store.get(c); assertEquals(0, s.todayTasks().size());
        assertTrue(Arrays.stream(c.getFilesDir().list()).anyMatch(n -> n.contains("unreadable")));
    }

    @Test public void coloursAreReadable() {
        for (int i = 0; i < 6; i++) for (int m = 0; m < 3; m++) {
            Palette p = Palette.of(i, m > 0, m == 2);
            for (int back : new int[]{p.bg, p.surface, p.field}) {
                assertTrue(ratio(p.text, back) >= 7);
                assertTrue(Palette.NAMES[i] + m + " sub " + ratio(p.sub, back), ratio(p.sub, back) >= 4.5);
                assertTrue(Palette.NAMES[i] + m + " accent " + ratio(p.accent, back), ratio(p.accent, back) >= 4.5);
            }
            assertTrue(ratio(p.onAccent, p.accent) >= 4.5);
        }
    }
    static double ratio(int a, int b) { double x = lum(a) + .05, y = lum(b) + .05; return Math.max(x, y) / Math.min(x, y); }
    static double lum(int c) { double r = 0; double[] k = {.0722, .7152, .2126}; for (int i = 0; i < 3; i++) { double v = ((c >> (8 * i)) & 255) / 255.0; r += k[i] * (v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4)); } return r; }

    // ---- screens ----

    ActivityController<MainActivity> ctl; MainActivity a;

    void launch() { ctl = Robolectric.buildActivity(MainActivity.class).setup(); a = ctl.get(); idle(); }
    void idle() { Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(700)); }
    View find(View v, Predicate<View> t) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) { View r = find(((ViewGroup) v).getChildAt(i), t); if (r != null) return r; }
        return t.test(v) ? v : null;
    }
    View by(String s) {
        View r = find(a.getWindow().getDecorView(), v -> s.contentEquals(String.valueOf(v.getContentDescription())) || v instanceof TextView && s.contentEquals(((TextView) v).getText()));
        assertNotNull("not on screen: " + s, r); return r;
    }
    boolean has(String s) { return find(a.getWindow().getDecorView(), v -> v instanceof TextView && ((TextView) v).getText().toString().contains(s)) != null; }
    void tap(String s) { View v = by(s); while (!v.isClickable()) v = (View) v.getParent(); assertTrue(s + " enabled", v.isEnabled()); assertTrue(s + " clickable", v.performClick()); idle(); }
    <T extends View> T type(Class<T> k) { return k.cast(find(a.getWindow().getDecorView(), k::isInstance)); }
    void slide(SeekBar b, int value) {
        float usable = b.getWidth() - b.getPaddingLeft() - b.getPaddingRight();
        float x = b.getPaddingLeft() + usable * (value + .3f - b.getMin()) / (b.getMax() - b.getMin());
        long t = android.os.SystemClock.uptimeMillis();
        for (int act : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP}) { MotionEvent e = MotionEvent.obtain(t, t, act, x, b.getHeight() / 2f, 0); b.dispatchTouchEvent(e); idle(); }
    }
    void shot(String n) {
        idle(); View v = a.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(b)); png(b, n);
    }
    void png(Bitmap b, String n) {
        try (OutputStream o = new FileOutputStream("shots/" + android.os.Build.VERSION.SDK_INT + "-" + n + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 90, o); } catch (IOException e) { throw new RuntimeException(e); }
    }

    @Test public void addTasksBothWays() {
        launch(); shot("empty");
        tap("Add task"); assertFalse(by("Add task").isEnabled());
        ((EditText) find(a.getWindow().getDecorView(), v -> v instanceof EditText && "What needs doing?".contentEquals(String.valueOf(((EditText) v).getHint())))).setText("Clean the kitchen");
        slide(type(SeekBar.class), 20); assertEquals(20, type(SeekBar.class).getProgress(), 1); assertEquals(String.valueOf(type(SeekBar.class).getProgress()), numberField().getText().toString()); numberField().setText("20"); assertEquals(20, type(SeekBar.class).getProgress());
        tap("Add task");
        assertEquals(20, s.todayTasks().get(0).weight, 0);
        tap("Add task"); titleField().setText("Write report"); tap("Percent");
        slide(type(SeekBar.class), 60); assertEquals(60, type(SeekBar.class).getProgress(), 1); numberField().setText("60");
        assertTrue(has("Counts as 30 effort"));
        for (int i = 0; i < 4; i++) tap("More parts");
        tap("Add to favourites"); shot("add-percent");
        tap("Add task");
        Task r = s.todayTasks().get(1);
        assertEquals(30, r.weight, 1e-9); assertEquals(5, r.parts); assertNotNull(s.favourite("write report"));
        for (int i = 0; i < 3; i++) tap("Write report, " + i + " of 5 parts done. Finish one part");
        assertTrue(has("36%")); // 18 of 50
        // Typing with a comma, back in effort mode
        tap("Write report"); tap("Effort"); numberField().setText("2,5"); tap("Save");
        assertEquals(2.5, r.weight, 0); assertEquals(3, r.done);
        assertEquals(2.5, s.favourite("Write report").weight, 0);
    }
    EditText titleField() { return (EditText) find(a.getWindow().getDecorView(), v -> v instanceof EditText && "What needs doing?".contentEquals(String.valueOf(((EditText) v).getHint()))); }
    EditText numberField() { return (EditText) find(a.getWindow().getDecorView(), v -> v instanceof EditText && v.getContentDescription() != null); }

    @Test public void tapPiecesTickUndoDelete() {
        Task t = add("Split", 10, 5, 0), u = add("Plain", 10, 1, 0); launch();
        PartsView p = type(PartsView.class);
        press(p, 2.5f / 5); assertEquals(3, t.done); press(p, 2.5f / 5); assertEquals(2, t.done); press(p, 4.9f / 5); assertEquals(5, t.done);
        tap("Split, 5 of 5 parts done. Undo one part"); assertEquals(4, t.done);
        tap("Plain, not done. Mark as done"); assertTrue(u.isDone()); assertTrue(has("90%"));
        tap("Plain"); tap("Delete"); assertEquals(1, s.todayTasks().size()); shot("undo"); tap("Undo"); assertEquals(2, s.todayTasks().size()); assertTrue(has("90%"));
        tap("Plain"); tap("Delete"); tap("Split, 4 of 5 parts done. Finish one part"); assertFalse("undo is gone after another change", has("Undo"));
        assertTrue(has("100%"));
    }
    void press(View v, float at) { long t = android.os.SystemClock.uptimeMillis(); for (int k : new int[]{0, 1}) v.dispatchTouchEvent(MotionEvent.obtain(t, t, k, v.getWidth() * at, v.getHeight() / 2f, 0)); idle(); }

    void sample() {
        add("Morning run", 15, 1, 1); add("Finish quarterly report", 30, 5, 3); add("Buy groceries", 8, 1, 1);
        add("Read two chapters", 10, 2, 0); add("Call the dentist about moving the appointment to January", 4, 1, 0); add("Tidy the hallway", 6, 1, 0);
        s.setFavourite(s.todayTasks().get(0), true); s.setFavourite(s.todayTasks().get(3), true); s.save();
    }

    @Test public void groupsAndFavourites() {
        sample(); launch(); shot("main"); tap("Saved"); tap("Save today as a group");
        ((EditText) type(EditText.class)).setText("Weekday"); type(Switch.class).performClick(); shot("group");
        tap("Save group"); assertEquals(6, s.groups.get(0).tasks.size()); assertTrue(s.groups.get(0).daily);
        shot("saved"); tap("Add Weekday to today"); assertEquals(12, s.todayTasks().size()); tap("Undo"); assertEquals(6, s.todayTasks().size());
        tap("Add Morning run to today"); assertEquals(7, s.todayTasks().size()); assertFalse(s.todayTasks().get(6).isDone());
        tap("Weekday, 6 tasks, added every day. Edit"); tap("Leave out Buy groceries"); tap("Save"); assertEquals(5, s.groups.get(0).tasks.size());
        a.onBackPressed(); idle(); assertFalse(has("Favourites"));
        tap("Add task"); tap("Fill in favourite Read two chapters"); assertEquals("Read two chapters", titleField().getText().toString()); shot("add-favourite");
        a.onBackPressed(); idle();
        // Midnight passes while the app is open
        Store.clock = () -> D.plusDays(1); c.sendBroadcast(new Intent(Intent.ACTION_TIME_TICK)); idle();
        assertEquals(5, s.todayTasks().size()); assertTrue(has("Friday 25 December"));
        shot("nextday"); tap("Earlier day"); assertTrue(has("Yesterday")); shot("yesterday"); a.onBackPressed(); idle(); assertTrue(has("Today"));
    }

    @Test public void themes() {
        sample(); launch(); tap("Options"); shot("options-light"); tap("Dark"); tap("Honey"); shot("options-dark");
        assertEquals(2, s.mode); assertEquals(4, s.palette); a.onBackPressed(); idle(); shot("main-dark");
        tap("Options"); tap("Black"); tap("Ocean"); a.onBackPressed(); idle(); shot("main-black");
        tap("Finish quarterly report"); shot("edit-black"); a.onBackPressed(); idle();
        tap("Options"); tap("Light"); tap("Clay"); a.onBackPressed(); idle(); shot("main-clay");
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land-420dpi") public void landscape() { sample(); launch(); shot("landscape"); tap("Add task"); shot("landscape-add"); }
    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi") public void smallPhoneLargeText() { RuntimeEnvironment.setFontScale(1.5f); sample(); launch(); shot("small"); tap("Add task"); shot("small-add"); tap("Close"); tap("Options"); shot("small-options"); }

    @Test @Config(sdk = 35) public void keyboardAndSystemBars() {
        sample(); launch(); float d = c.getResources().getDisplayMetrics().density;
        android.view.WindowInsets.Builder b = new android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, (int) (36 * d), 0, 0))
            .setInsets(android.view.WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, 0, (int) (48 * d)));
        View root = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        root.dispatchApplyWindowInsets(b.build()); shot("bars");
        tap("Add task"); titleField().setText("Water the plants");
        root.dispatchApplyWindowInsets(b.setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, (int) (310 * d))).build()); shot("keyboard");
        int[] at = new int[2]; View add = by("Add task"); add.getLocationInWindow(at);
        assertTrue("button is above the keyboard", at[1] + add.getHeight() <= (850 - 310) * d + 1);
    }

    @Test public void percentWithNothingToCompareAndManyParts() {
        launch(); tap("Add task"); titleField().setText("First"); tap("Percent"); assertFalse(type(SeekBar.class).isEnabled());
        for (int i = 0; i < 29; i++) tap("More parts"); assertFalse(by("More parts").isEnabled()); shot("first-percent"); tap("Add task");
        assertEquals(10, s.todayTasks().get(0).weight, 0); assertEquals(30, s.todayTasks().get(0).parts); shot("thirty");
    }

    @Test public void widget() {
        sample();
        for (int m = 0; m < 3; m++) {
            s.mode = m; s.save();
            android.os.Bundle o = new android.os.Bundle(); o.putInt("appWidgetMinWidth", 330);
            View v = BarWidget.views(c, o).apply(c, new FrameLayout(c));
            assertEquals("56%", ((TextView) v.findViewById(R.id.percent)).getText().toString());
            assertEquals("2 of 6 done", ((TextView) v.findViewById(R.id.label)).getText().toString());
            float d = c.getResources().getDisplayMetrics().density; int w = (int) (330 * d), h = (int) (80 * d);
            v.measure(View.MeasureSpec.makeMeasureSpec(w, 1 << 30), View.MeasureSpec.makeMeasureSpec(h, 1 << 30)); v.layout(0, 0, w, h);
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(b); k.drawColor(0xFF7C8FA3); v.draw(k); png(b, "widget" + m);
        }
        assertEquals("the app and the widget agree", 56, Calc.percent(s.todayTasks()));
        android.appwidget.AppWidgetManager mgr = android.appwidget.AppWidgetManager.getInstance(c);
        int id = Shadows.shadowOf(mgr).createWidget(BarWidget.class, R.layout.widget);
        s.todayTasks().get(5).done = 1; s.save();
        assertEquals("64%", ((TextView) Shadows.shadowOf(mgr).getViewFor(id).findViewById(R.id.percent)).getText().toString());
        assertFalse(Shadows.shadowOf(c.getSystemService(AlarmManager.class)).getScheduledAlarms().isEmpty());
        Store.clock = () -> D.plusDays(1); new DayReceiver().onReceive(c, new Intent());
        assertEquals("40%", ((TextView) Shadows.shadowOf(mgr).getViewFor(id).findViewById(R.id.percent)).getText().toString());
    }
}
