package app.tally.tasks;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/** Everything the app remembers, kept in one small file on the phone. Main thread only. */
final class Store {
    static final int MODE_SYSTEM = 0, MODE_LIGHT = 1, MODE_DARK = 2, MODE_BLACK = 3;
    private static final int KEEP_DAYS = 400;

    static final class Day {
        /** True once the daily groups and unfinished tasks have been brought in. */
        boolean started;
        final List<Task> tasks = new ArrayList<>();
    }

    private static Store instance;
    static Supplier<LocalDate> clock = LocalDate::now;

    final TreeMap<LocalDate, Day> days = new TreeMap<>();
    final List<Task> favourites = new ArrayList<>();
    final List<Group> groups = new ArrayList<>();
    int mode = MODE_SYSTEM;
    int palette = 0;
    boolean carryOver = true;
    boolean percentEntry = false;

    /** Told about every change, so the screen can drop an Undo that no longer fits. */
    Runnable onSave;

    private final Context context;
    private final File file;

    static Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }

    static void forget() { instance = null; }

    private Store(Context c) {
        context = c;
        file = new File(c.getFilesDir(), "tally.json");
        AtomicFile f = new AtomicFile(file);
        try {
            read(new String(f.readFully(), StandardCharsets.UTF_8));
        } catch (java.io.FileNotFoundException e) {
            // First start.
        } catch (IOException | JSONException | RuntimeException e) {
            // Keep the unreadable file instead of overwriting it.
            Log.e("Tally", "Could not read saved tasks", e);
            clear();
            if (!file.renameTo(new File(c.getFilesDir(), "tally-unreadable-" + System.currentTimeMillis() + ".json")))
                Log.e("Tally", "Could not set the unreadable file aside");
        }
    }

    // ---- days ----

    static LocalDate today() { return clock.get(); }

    /** Today's list. Sets the day up first if this is the first time it is needed. */
    List<Task> todayTasks() {
        LocalDate now = today();
        Day day = days.get(now);
        if (day == null || !day.started) {
            startDay(now);
            save();
            day = days.get(now);
        }
        return day.tasks;
    }

    List<Task> tasksOn(LocalDate date) {
        if (date.equals(today())) return todayTasks();
        Day d = days.get(date);
        return d == null ? Collections.emptyList() : d.tasks;
    }

    private void startDay(LocalDate now) {
        Day day = days.computeIfAbsent(now, k -> new Day());
        day.started = true;

        Set<String> names = names(day.tasks);
        List<Task> daily = new ArrayList<>();
        for (Group g : groups) {
            if (!g.daily) continue;
            // Two daily groups may share a task; it should only show up once.
            Set<String> before = new HashSet<>(names);
            for (Task t : g.tasks) {
                if (before.contains(t.key())) continue;
                daily.add(t.copy(false));
                names.add(t.key());
            }
        }
        Map.Entry<LocalDate, Day> last = days.lowerEntry(now);
        if (carryOver && last != null) {
            for (Task t : last.getValue().tasks) {
                if (!t.isDone() && !names.contains(t.key())) day.tasks.add(t.copy(true));
            }
        }
        day.tasks.addAll(daily);
        days.headMap(now.minusDays(KEEP_DAYS)).clear();
    }

    /** The nearest earlier day that has tasks, or null. */
    LocalDate before(LocalDate date) {
        for (Map.Entry<LocalDate, Day> e : days.headMap(date, false).descendingMap().entrySet())
            if (!e.getValue().tasks.isEmpty()) return e.getKey();
        return null;
    }

    /** The nearest later day that has tasks, never past today. Null when already on today. */
    LocalDate after(LocalDate date) {
        LocalDate now = today();
        if (!date.isBefore(now)) return null;
        for (Map.Entry<LocalDate, Day> e : days.subMap(date, false, now, false).entrySet())
            if (!e.getValue().tasks.isEmpty()) return e.getKey();
        return now;
    }

    private static Set<String> names(List<Task> tasks) {
        Set<String> s = new HashSet<>();
        for (Task t : tasks) s.add(t.key());
        return s;
    }

    // ---- favourites ----

    Task favourite(String title) {
        String k = Task.key(title);
        for (Task t : favourites) if (t.key().equals(k)) return t;
        return null;
    }

    void setFavourite(Task t, boolean on) {
        Task old = favourite(t.title);
        if (!on) {
            if (old != null) favourites.remove(old);
        } else if (old != null) {
            favourites.set(favourites.indexOf(old), t.copy(false));
        } else {
            favourites.add(t.copy(false));
        }
    }

    // ---- groups ----

    Group groupNamed(String name) {
        for (Group g : groups) if (Task.key(g.name).equals(Task.key(name))) return g;
        return null;
    }

    /** Saves a day under a name. A group that already has the name is replaced. */
    Group saveGroup(String name, List<Task> tasks, boolean daily) {
        Group g = groupNamed(name);
        if (g == null) {
            g = new Group();
            groups.add(g);
        }
        g.name = name.trim();
        g.daily = daily;
        List<Task> copies = new ArrayList<>();
        for (Task t : tasks) copies.add(t.copy(false));
        g.tasks.clear();
        g.tasks.addAll(copies);
        return g;
    }

    void addGroupToToday(Group g) {
        List<Task> list = todayTasks();
        for (Task t : g.tasks) list.add(t.copy(false));
    }

    // ---- saving ----

    void save() {
        AtomicFile f = new AtomicFile(file);
        FileOutputStream out = null;
        try {
            out = f.startWrite();
            out.write(snapshot().getBytes(StandardCharsets.UTF_8));
            f.finishWrite(out);
        } catch (IOException e) {
            Log.e("Tally", "Could not save tasks", e);
            if (out != null) f.failWrite(out);
        }
        BarWidget.refresh(context);
        if (onSave != null) onSave.run();
    }

    String snapshot() {
        try {
            JSONObject d = new JSONObject();
            for (Map.Entry<LocalDate, Day> e : days.entrySet())
                d.put(e.getKey().toString(), new JSONObject()
                        .put("started", e.getValue().started).put("tasks", toJson(e.getValue().tasks)));
            JSONArray g = new JSONArray();
            for (Group x : groups) g.put(x.toJson());
            return new JSONObject().put("version", 1).put("days", d).put("favourites", toJson(favourites))
                    .put("groups", g).put("mode", mode).put("palette", palette)
                    .put("carryOver", carryOver).put("percentEntry", percentEntry).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    void restore(String snapshot) {
        try {
            clear();
            read(snapshot);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        save();
    }

    private void clear() {
        days.clear();
        favourites.clear();
        groups.clear();
    }

    private void read(String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        JSONObject d = o.getJSONObject("days");
        for (java.util.Iterator<String> it = d.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONObject x = d.getJSONObject(k);
            Day day = new Day();
            day.started = x.optBoolean("started");
            addAll(day.tasks, x.getJSONArray("tasks"));
            days.put(LocalDate.parse(k), day);
        }
        addAll(favourites, o.getJSONArray("favourites"));
        JSONArray g = o.getJSONArray("groups");
        for (int i = 0; i < g.length(); i++) groups.add(Group.fromJson(g.getJSONObject(i)));
        mode = o.optInt("mode", MODE_SYSTEM);
        palette = o.optInt("palette", 0);
        carryOver = o.optBoolean("carryOver", true);
        percentEntry = o.optBoolean("percentEntry", false);
    }

    private static void addAll(List<Task> to, JSONArray a) throws JSONException {
        for (int i = 0; i < a.length(); i++) to.add(Task.fromJson(a.getJSONObject(i)));
    }

    static JSONArray toJson(List<Task> tasks) throws JSONException {
        JSONArray a = new JSONArray();
        for (Task t : tasks) a.put(t.toJson());
        return a;
    }
}
