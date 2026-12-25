package app.tally.tasks;

import android.graphics.Paint;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One task in the list. */
final class RowView extends LinearLayout {
    private final MainActivity a;
    private final Ui ui;
    private final CheckView check;
    private final TextView title, info;
    private final PartsView pieces;
    private final ImageView star;
    private Task task;

    RowView(MainActivity a) {
        super(a);
        this.a = a;
        ui = a.ui;
        setOrientation(VERTICAL);

        LinearLayout row = ui.row();
        check = new CheckView(a, ui.p);
        ui.button(check, null, this::tick);
        ui.role(check, android.widget.CheckBox.class.getName());
        check.setBackground(ui.ripple(null, 24));
        row.addView(check, ui.lp(ui.dp(48), ui.dp(48)));

        LinearLayout words = ui.column();
        words.setPadding(ui.dp(6), ui.dp(12), ui.dp(6), ui.dp(12));
        title = ui.text("", 17, ui.p.text, Ui.REGULAR);
        info = ui.note("");
        words.addView(title);
        words.addView(info, ui.wide(2));
        words.setBackground(ui.ripple(null, 12));
        ui.button(words, null, () -> a.edit(task));
        row.addView(words, ui.fill());

        star = ui.icon(R.drawable.ic_star, ui.p.sub, "", this::toggleStar);
        row.addView(star, ui.lp(ui.dp(48), ui.dp(48)));
        addView(row);

        pieces = new PartsView(a, ui.p);
        pieces.onSet = n -> set(n);
        pieces.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams l = ui.lp(Ui.MATCH, ui.dp(30));
        l.setMarginStart(ui.dp(54));
        l.setMarginEnd(ui.dp(14));
        l.topMargin = ui.dp(-10);
        l.bottomMargin = ui.dp(6);
        addView(pieces, l);
    }

    void bind(Task t, double total) {
        task = t;
        boolean done = t.isDone();
        title.setText(t.title);
        title.setTextColor(done ? ui.p.sub : ui.p.text);
        title.setPaintFlags(done ? title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG
                : title.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        double share = 100 * t.weight / total;
        String s = Ui.effort(t.weight) + "  ·  " + (share < 1 ? "<1" : String.valueOf(Math.round(share))) + "% of day";
        if (t.parts > 1) s += "  ·  " + t.done + "/" + t.parts;
        info.setText(s);
        check.set(t.fraction());
        check.setContentDescription(t.parts > 1
                ? t.title + ", " + t.done + " of " + t.parts + " parts done. " + (done ? "Undo one part" : "Finish one part")
                : t.title + (done ? ", done. Mark as not done" : ", not done. Mark as done"));
        pieces.setVisibility(t.parts > 1 ? VISIBLE : GONE);
        pieces.set(t.parts, t.done);
        boolean fav = a.store.favourite(t.title) != null;
        star.setImageResource(fav ? R.drawable.ic_star_on : R.drawable.ic_star);
        star.setImageTintList(android.content.res.ColorStateList.valueOf(
                fav ? ui.p.accent : Palette.mix(ui.p.bg, ui.p.sub, .75f)));
        star.setContentDescription((fav ? "Remove " + t.title + " from" : "Add " + t.title + " to") + " favourites");
    }

    private void tick() { set(task.isDone() ? task.done - 1 : task.done + 1); }

    private void set(int done) {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        task.done = Math.max(0, Math.min(task.parts, done));
        a.store.save();
        a.showTasks(false);
    }

    private void toggleStar() {
        a.store.setFavourite(task, a.store.favourite(task.title) == null);
        a.store.save();
        a.showTasks(false);
    }
}
