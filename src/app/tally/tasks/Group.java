package app.tally.tasks;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A saved day: a named set of tasks that can be added again in one go. */
final class Group {
    String id = UUID.randomUUID().toString();
    String name = "";
    boolean daily;
    final List<Task> tasks = new ArrayList<>();

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("name", name).put("daily", daily)
                .put("tasks", Store.toJson(tasks));
    }

    static Group fromJson(JSONObject o) throws JSONException {
        Group g = new Group();
        g.id = o.optString("id", g.id);
        g.name = o.getString("name");
        g.daily = o.optBoolean("daily");
        JSONArray a = o.getJSONArray("tasks");
        for (int i = 0; i < a.length(); i++) g.tasks.add(Task.fromJson(a.getJSONObject(i)));
        return g;
    }
}
