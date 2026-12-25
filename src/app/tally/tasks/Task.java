package app.tally.tasks;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;
import java.util.UUID;

/** One task. The weight is always a plain number; percentages are converted before they get here. */
final class Task {
    static final int MAX_PARTS = 30;

    String id = UUID.randomUUID().toString();
    String title = "";
    double weight = Calc.DEFAULT_WEIGHT;
    int parts = 1;
    int done = 0;

    Task() {}

    Task(String title, double weight, int parts) {
        this.title = title;
        this.weight = weight;
        this.parts = Math.max(1, Math.min(MAX_PARTS, parts));
    }

    /** A copy with its own id. Finished parts are only kept when asked for. */
    Task copy(boolean keepProgress) {
        Task t = new Task(title, weight, parts);
        t.done = keepProgress ? done : 0;
        return t;
    }

    boolean isDone() { return done >= parts; }

    double fraction() { return (double) done / parts; }

    String key() { return key(title); }

    static String key(String title) { return title.trim().toLowerCase(Locale.ROOT); }

    /** Changes the number of parts without losing what was already finished. */
    void setParts(int n) {
        n = Math.max(1, Math.min(MAX_PARTS, n));
        if (n == parts) return;
        done = isDone() ? n : Math.min(done, n - 1);
        parts = n;
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("title", title).put("weight", weight)
                .put("parts", parts).put("done", done);
    }

    static Task fromJson(JSONObject o) throws JSONException {
        double w = o.getDouble("weight");
        Task t = new Task(o.getString("title"), w > 0 ? w : Calc.DEFAULT_WEIGHT, o.optInt("parts", 1));
        t.id = o.optString("id", t.id);
        t.done = Math.max(0, Math.min(t.parts, o.optInt("done", 0)));
        return t;
    }
}
