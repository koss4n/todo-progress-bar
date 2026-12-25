package app.tally.tasks;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Saved days and favourites, ready to be added to today. */
final class SavedSheet extends Sheet {
    SavedSheet(MainActivity a) {
        super(a, "Saved");
        reload();
    }

    @Override
    void reload() {
        content.removeAllViews();
        content.addView(ui.heading("Days"), ui.wide(4));
        for (Group g : store.groups) content.addView(groupRow(g), ui.wide(4));
        boolean empty = a.visibleTasks().isEmpty();
        if (store.groups.isEmpty())
            content.addView(ui.note("Save a day's tasks as a group to repeat them later, by hand or every day."), ui.wide(4));
        if (!empty)
            content.addView(ui.soft(a.isToday() ? "Save today as a group" : "Save this day as a group",
                    () -> a.show(new GroupSheet(a, null))), ui.wide(12));
        else if (store.groups.isEmpty())
            content.addView(ui.note("There are no tasks on this day to save yet."), ui.wide(4));

        content.addView(ui.heading("Favourites"), ui.wide(28));
        if (store.favourites.isEmpty())
            content.addView(ui.note("Tap the star on a task to keep it here."), ui.wide(4));
        for (Task f : store.favourites) content.addView(favouriteRow(f), ui.wide(4));
    }

    private View groupRow(Group g) {
        LinearLayout row = ui.row();
        LinearLayout words = ui.column();
        words.setPadding(0, ui.dp(8), ui.dp(8), ui.dp(8));
        words.addView(ui.oneLine(ui.body(g.name)));
        words.addView(ui.oneLine(ui.note(Ui.count(g.tasks.size()) + (g.daily ? "  ·  every day" : ""))), ui.wide(2));
        words.setBackground(ui.ripple(null, 10));
        ui.button(words, g.name + ", " + Ui.count(g.tasks.size()) + (g.daily ? ", added every day" : "") + ". Edit",
                () -> a.show(new GroupSheet(a, g)));
        row.addView(words, ui.fill());
        TextView add = ui.quiet("Add", p.accent, () -> {
            String before = store.snapshot();
            store.addGroupToToday(g);
            store.save();
            a.showTasks(false);
            a.snack("Added " + Ui.count(g.tasks.size()) + " to today", before);
        });
        add.setContentDescription("Add " + g.name + " to today");
        row.addView(add);
        return row;
    }

    private View favouriteRow(Task f) {
        LinearLayout row = ui.row();
        LinearLayout.LayoutParams l = ui.lp(ui.dp(48), ui.dp(48));
        l.setMarginStart(ui.dp(-14));
        row.addView(ui.icon(R.drawable.ic_star_on, p.accent, "Remove " + f.title + " from favourites", () -> {
            String before = store.snapshot();
            store.setFavourite(f, false);
            store.save();
            reload();
            a.showTasks(false);
            a.snack("Removed from favourites", before);
        }), l);
        LinearLayout words = ui.column();
        words.setPadding(ui.dp(2), ui.dp(8), ui.dp(8), ui.dp(8));
        words.addView(ui.oneLine(ui.body(f.title)));
        words.addView(ui.oneLine(ui.note(Ui.describe(f))), ui.wide(2));
        row.addView(words, ui.fill());
        TextView add = ui.quiet("Add", p.accent, () -> {
            String before = store.snapshot();
            store.todayTasks().add(f.copy(false));
            store.save();
            a.showTasks(false);
            a.snack("Added to today", before);
        });
        add.setContentDescription("Add " + f.title + " to today");
        row.addView(add);
        return row;
    }
}
