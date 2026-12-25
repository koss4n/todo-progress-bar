package app.tally.tasks;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Add a task, or change one. */
final class TaskSheet extends Sheet {
    static final int SLIDER_EFFORT = 50, SLIDER_PERCENT = 95;

    private final Task task;       // null when adding
    private double others;         // weight of everything else on the same day
    private final EditText title, number;
    private final TextView unit, caption, partsLabel, partsNote, save;
    private final SeekBar slider;
    private final ImageView fewer, more, star;
    private final LinearLayout modes;
    private double weight;
    private int parts;
    private boolean percent, favourite, updating;

    TaskSheet(MainActivity a, Task task) {
        super(a, task == null ? "New task" : "Edit task");
        this.task = task;
        others = weightOfOthers();
        weight = task == null ? Calc.DEFAULT_WEIGHT : task.weight;
        parts = task == null ? 1 : task.parts;
        percent = store.percentEntry;
        favourite = task != null && store.favourite(task.title) != null;

        LinearLayout top = ui.row();
        title = ui.field("What needs doing?", task == null ? "" : task.title);
        top.addView(title, ui.fill());
        star = ui.icon(R.drawable.ic_star, p.sub, "", () -> {
            favourite = !favourite;
            showStar();
        });
        LinearLayout.LayoutParams sl = ui.lp(ui.dp(48), ui.dp(48));
        sl.setMarginStart(ui.dp(4));
        sl.setMarginEnd(ui.dp(-12));
        top.addView(star, sl);
        content.addView(top, ui.wide(4));

        if (task == null && !store.favourites.isEmpty()) content.addView(favouriteChips(), ui.wide(10));

        // Weight
        LinearLayout head = ui.row();
        head.addView(ui.heading("Weight"), ui.fill());
        number = ui.field("", "");
        number.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        number.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        number.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});
        number.setTypeface(Ui.MEDIUM);
        number.setTextSize(20);
        number.setGravity(Gravity.CENTER);
        number.setMinWidth(ui.dp(76));
        number.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        number.setSelectAllOnFocus(true);
        head.addView(number, ui.lp(Ui.WRAP, Ui.WRAP));
        unit = ui.text("", 16, p.sub, Ui.REGULAR);
        unit.setMinWidth(ui.dp(52));
        unit.setPadding(ui.dp(8), 0, 0, 0);
        head.addView(unit);
        content.addView(head, ui.wide(22));

        modes = ui.choices(new String[]{"Effort", "Percent"}, percent ? 1 : 0, i -> {
            percent = i == 1;
            store.percentEntry = percent;
            store.save();
            showWeight(true);
        });
        content.addView(modes, ui.wide(12));

        slider = ui.slider(1, SLIDER_EFFORT);
        LinearLayout.LayoutParams l = ui.wide(8);
        l.leftMargin = l.rightMargin = ui.dp(-14);
        content.addView(slider, l);
        caption = ui.note("");
        content.addView(caption, ui.wide(2));

        // Parts
        LinearLayout split = ui.row();
        LinearLayout words = ui.column();
        words.addView(ui.heading("Split into parts"));
        partsNote = ui.note("");
        words.addView(partsNote, ui.wide(2));
        split.addView(words, ui.fill());
        fewer = ui.icon(R.drawable.ic_minus, p.text, "Fewer parts", () -> setParts(parts - 1));
        more = ui.icon(R.drawable.ic_add, p.text, "More parts", () -> setParts(parts + 1));
        partsLabel = ui.text("", 20, p.text, Ui.MEDIUM);
        partsLabel.setGravity(Gravity.CENTER);
        partsLabel.setMinWidth(ui.dp(36));
        split.addView(fewer, ui.lp(ui.dp(48), ui.dp(48)));
        split.addView(partsLabel);
        split.addView(more, ui.lp(ui.dp(48), ui.dp(48)));
        content.addView(split, ui.wide(24));

        // Footer
        footer.setVisibility(VISIBLE);
        if (task != null) {
            footer.addView(ui.quiet("Delete", p.sub, this::delete));
            View gap = new View(a);
            footer.addView(gap, ui.lp(ui.dp(8), 1));
        }
        save = ui.primary(task == null ? "Add task" : "Save", this::save);
        footer.addView(save, ui.fill());

        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                if (!fromUser) return;
                weight = percent ? Calc.weightFor(value, others) : value;
                showWeight(true);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                a.hideKeyboard();
                number.clearFocus();
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {}
        });
        number.addTextChangedListener(new Changed(() -> {
            if (updating) return;
            double v = Calc.parse(number.getText().toString());
            if (v <= 0) return;
            weight = percent ? Calc.weightFor(v, others) : Calc.clamp(v);
            showWeight(false);
        }));
        number.setOnFocusChangeListener((v, focused) -> {
            if (!focused) showWeight(true);
        });
        title.addTextChangedListener(new Changed(this::showSave));

        showStar();
        showWeight(true);
        setParts(parts);
        showSave();
    }

    private View favouriteChips() {
        HorizontalScrollView s = new HorizontalScrollView(a);
        s.setHorizontalScrollBarEnabled(false);
        s.setClipToPadding(false);
        LinearLayout line = ui.row();
        for (Task f : store.favourites) {
            TextView chip = ui.oneLine(ui.soft(f.title, () -> use(f)));
            chip.setTextSize(15);
            chip.setMaxWidth(ui.dp(220));
            chip.setContentDescription("Fill in favourite " + f.title);
            LinearLayout.LayoutParams l = ui.lp(Ui.WRAP, Ui.WRAP);
            l.setMarginEnd(ui.dp(8));
            line.addView(chip, l);
        }
        s.addView(line);
        return s;
    }

    private void use(Task f) {
        title.setText(f.title);
        title.setSelection(f.title.length());
        weight = f.weight;
        favourite = true;
        a.hideKeyboard();
        number.clearFocus();
        showStar();
        showWeight(true);
        setParts(f.parts);
    }

    private void showStar() {
        star.setImageResource(favourite ? R.drawable.ic_star_on : R.drawable.ic_star);
        star.setImageTintList(android.content.res.ColorStateList.valueOf(favourite ? p.accent : p.sub));
        star.setContentDescription(favourite ? "Remove from favourites" : "Add to favourites");
    }

    private void showWeight(boolean number) {
        updating = true;
        boolean first = others <= 0;
        double share = Calc.share(weight, others);
        boolean open = !percent || !first;
        if (number) this.number.setText(Calc.format(percent ? share : weight));
        this.number.setEnabled(open);
        unit.setText(percent ? "%" : "effort");
        this.number.setContentDescription(percent ? "Percent of the day" : "Effort");
        slider.setMax(percent ? SLIDER_PERCENT : SLIDER_EFFORT);
        slider.setProgress((int) Math.round(percent ? share : weight));
        slider.setEnabled(open);
        slider.setAlpha(open ? 1 : .4f);
        slider.setContentDescription(percent ? "Percent of the day" : "Effort");
        if (percent) {
            caption.setText(first ? "Nothing to compare with yet, so this counts as " + Ui.effort(weight) + "."
                    : "Counts as " + Ui.effort(weight) + " next to the other tasks.");
        } else {
            caption.setText(first ? "The only task so far, so it is the whole day."
                    : Calc.format(share) + "% of the day.");
        }
        updating = false;
    }

    private void setParts(int n) {
        parts = Math.max(1, Math.min(Task.MAX_PARTS, n));
        partsLabel.setText(String.valueOf(parts));
        partsNote.setText(parts == 1 ? "Not split" : "Tick off 1/" + parts + ", 2/" + parts + " and so on");
        fewer.setEnabled(parts > 1);
        fewer.setAlpha(parts > 1 ? 1 : .35f);
        more.setEnabled(parts < Task.MAX_PARTS);
        more.setAlpha(parts < Task.MAX_PARTS ? 1 : .35f);
    }

    private void showSave() {
        boolean ok = title.getText().toString().trim().length() > 0;
        save.setEnabled(ok);
        save.setAlpha(ok ? 1 : .45f);
    }

    private void save() {
        String name = title.getText().toString().trim();
        if (name.isEmpty()) return;
        Task t = task == null ? new Task() : task;
        Task old = task == null ? null : store.favourite(task.title);
        t.title = name;
        t.weight = weight;
        t.setParts(parts);
        // Keep an existing favourite in step when the task is renamed or changed.
        if (old != null && store.favourite(name) != old) {
            store.favourites.remove(old);
        }
        store.setFavourite(t, favourite);
        if (task == null) a.visibleTasks().add(t);
        store.save();
        close();
        a.showTasks(task == null);
    }

    private void delete() {
        String before = store.snapshot();
        a.visibleTasks().remove(task);
        store.save();
        close();
        a.showTasks(false);
        a.snack("Task deleted", before);
    }

    boolean isNew() { return task == null; }

    private double weightOfOthers() {
        double sum = 0;
        for (Task t : a.visibleTasks()) if (t != task) sum += t.weight;
        return sum;
    }

    @Override
    void reload() {
        others = weightOfOthers();
        showWeight(true);
    }

    void focusTitle() { a.showKeyboard(title); }

    private static final class Changed implements TextWatcher {
        private final Runnable run;

        Changed(Runnable run) { this.run = run; }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {}

        @Override
        public void afterTextChanged(Editable s) { run.run(); }
    }
}
