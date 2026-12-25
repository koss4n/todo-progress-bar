package app.tally.tasks;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Save the day on screen as a group, or change a saved one. */
final class GroupSheet extends Sheet {
    private final Group group; // null when saving a new one
    private final List<Task> tasks;
    private final EditText name;
    private final TextView note, save;
    private final Switch daily;
    private final LinearLayout list;

    GroupSheet(MainActivity a, Group group) {
        super(a, group == null ? "Save day as a group" : "Edit group");
        this.group = group;
        tasks = new ArrayList<>(group == null ? a.visibleTasks() : group.tasks);

        name = ui.field("Name, for example Weekday", group == null ? "" : group.name);
        content.addView(name, ui.wide(4));
        note = ui.note("");
        note.setVisibility(GONE);
        content.addView(note, ui.wide(6));
        daily = ui.toggle("Add every day", "Adds itself to each new day, starting tomorrow",
                group != null && group.daily, (v, on) -> {});
        content.addView(daily, ui.wide(14));
        list = ui.column();
        content.addView(list, ui.wide(16));

        footer.setVisibility(VISIBLE);
        if (group != null) footer.addView(ui.quiet("Delete", p.sub, this::delete));
        save = ui.primary(group == null ? "Save group" : "Save", this::save);
        LinearLayout.LayoutParams l = ui.fill();
        if (group != null) l.setMarginStart(ui.dp(8));
        footer.addView(save, l);
        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) { showState(); }
        });
        showList();
    }

    private void showList() {
        list.removeAllViews();
        list.addView(ui.heading(Ui.count(tasks.size())));
        for (Task t : tasks) {
            LinearLayout row = ui.row();
            LinearLayout words = ui.column();
            words.setPadding(0, ui.dp(6), ui.dp(8), ui.dp(6));
            words.addView(ui.oneLine(ui.body(t.title)));
            words.addView(ui.oneLine(ui.note(Ui.describe(t))), ui.wide(1));
            row.addView(words, ui.fill());
            LinearLayout.LayoutParams l = ui.lp(ui.dp(48), ui.dp(48));
            l.setMarginEnd(ui.dp(-12));
            row.addView(ui.icon(R.drawable.ic_close, p.sub, "Leave out " + t.title, () -> {
                tasks.remove(t);
                showList();
            }), l);
            list.addView(row, ui.wide(4));
        }
        showState();
    }

    private Group clash() {
        Group g = store.groupNamed(name.getText().toString());
        return g == group ? null : g;
    }

    private void showState() {
        String n = name.getText().toString().trim();
        Group other = n.isEmpty() ? null : clash();
        note.setVisibility(other == null ? GONE : VISIBLE);
        if (other != null) note.setText("This replaces the group you already have called " + other.name + ".");
        boolean ok = !n.isEmpty() && !tasks.isEmpty();
        save.setEnabled(ok);
        save.setAlpha(ok ? 1 : .45f);
    }

    private void save() {
        String n = name.getText().toString().trim();
        if (n.isEmpty() || tasks.isEmpty()) return;
        String before = store.snapshot();
        Group other = clash();
        if (group != null) {
            if (other != null) store.groups.remove(other);
            group.name = n;
        }
        store.saveGroup(n, tasks, daily.isChecked());
        store.save();
        a.show(new SavedSheet(a));
        if (other != null) a.snack("Group replaced", before);
    }

    private void delete() {
        String before = store.snapshot();
        store.groups.remove(group);
        store.save();
        a.show(new SavedSheet(a));
        a.snack("Group deleted", before);
    }

    /** Closing goes back to the saved list it was opened from. */
    @Override
    void close() {
        a.hideKeyboard();
        a.show(new SavedSheet(a));
    }

    @Override
    void reload() { a.show(new SavedSheet(a)); }

    void focusName() { if (group == null) a.showKeyboard(name); }
}
