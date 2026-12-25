package app.tally.tasks;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Small builders so every screen is made of the same few pieces. */
final class Ui {
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);

    final Context c;
    final Palette p;
    private final float density;

    Ui(Context c, Palette p) {
        this.c = c;
        this.p = p;
        density = c.getResources().getDisplayMetrics().density;
    }

    int dp(float v) { return Math.round(v * density); }

    // ---- layout ----

    LinearLayout column() {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(0, WRAP, 1); }

    LinearLayout.LayoutParams wide(float top) {
        LinearLayout.LayoutParams l = lp(MATCH, WRAP);
        l.topMargin = dp(top);
        return l;
    }

    // ---- text ----

    TextView text(CharSequence s, float sp, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    TextView body(CharSequence s) { return text(s, 16, p.text, REGULAR); }

    TextView note(CharSequence s) { return text(s, 14, p.sub, REGULAR); }

    TextView heading(CharSequence s) {
        TextView t = text(s, 15, p.text, MEDIUM);
        heading(t);
        return t;
    }

    void heading(TextView t) {
        if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
    }

    TextView oneLine(TextView t) {
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    // ---- shapes ----

    GradientDrawable shape(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    Drawable ripple(Drawable content, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(Palette.alpha(p.text, .12f)), content, shape(Color.WHITE, radius));
    }

    // ---- controls ----

    ImageView icon(int res, int color, String description, Runnable tap) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setBackground(ripple(null, 24));
        button(v, description, tap);
        return v;
    }

    /** The one filled button on a screen. */
    TextView primary(String label, Runnable tap) {
        return pill(label, p.onAccent, shape(p.accent, 26), 52, 24, tap);
    }

    TextView quiet(String label, int color, Runnable tap) {
        return pill(label, color, null, 48, 16, tap);
    }

    TextView soft(String label, Runnable tap) {
        return pill(label, p.accent, shape(p.field, 24), 48, 18, tap);
    }

    private TextView pill(String label, int color, Drawable back, float height, float side, Runnable tap) {
        TextView t = text(label, 16, color, MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(height));
        t.setPadding(dp(side), dp(6), dp(side), dp(6));
        t.setBackground(ripple(back, height / 2));
        button(t, null, tap);
        return t;
    }

    void button(View v, String description, Runnable tap) {
        if (description != null) v.setContentDescription(description);
        v.setOnClickListener(x -> tap.run());
        role(v, android.widget.Button.class.getName());
    }

    void role(View v, String className) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(className);
            }
        });
    }

    EditText field(String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(17);
        e.setTextColor(p.text);
        e.setHintTextColor(p.sub);
        e.setHighlightColor(Palette.alpha(p.accent, .3f));
        e.setBackground(shape(p.field, 14));
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        e.setMinHeight(dp(52));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            e.setTextCursorDrawable(cursor());
            for (Drawable d : new Drawable[]{e.getTextSelectHandle(), e.getTextSelectHandleLeft(), e.getTextSelectHandleRight()})
                if (d != null) d.mutate().setTint(p.accent);
        }
        return e;
    }

    private Drawable cursor() {
        GradientDrawable g = shape(p.accent, 1);
        g.setSize(dp(2), dp(20));
        return g;
    }

    SeekBar slider(int min, int max) {
        SeekBar s = new SeekBar(c);
        s.setMin(min);
        s.setMax(max);
        GradientDrawable track = shape(p.track, 3), fill = shape(p.accent, 3);
        LayerDrawable d = new LayerDrawable(new Drawable[]{track,
                new ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL)});
        d.setId(0, android.R.id.background);
        d.setId(1, android.R.id.progress);
        for (int i = 0; i < 2; i++) {
            d.setLayerHeight(i, dp(6));
            d.setLayerGravity(i, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL);
        }
        s.setProgressDrawable(d);
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(p.accent);
        thumb.setStroke(dp(3), p.surface);
        thumb.setSize(dp(28), dp(28));
        s.setThumb(thumb);
        s.setThumbOffset(dp(14));
        s.setSplitTrack(false);
        s.setPadding(dp(14), dp(10), dp(14), dp(10));
        s.setMinimumHeight(dp(48));
        s.setBackground(null);
        return s;
    }

    /** A line of text with a switch. The whole line can be tapped. */
    Switch toggle(String title, String note, boolean on, android.widget.CompoundButton.OnCheckedChangeListener changed) {
        Switch s = new Switch(c);
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(title);
        if (note != null) {
            int start = b.length() + 1;
            b.append("\n").append(note);
            b.setSpan(new android.text.style.ForegroundColorSpan(p.sub), start, b.length(), 0);
            b.setSpan(new android.text.style.AbsoluteSizeSpan(14, true) {
                @Override
                public void updateDrawState(android.text.TextPaint t) { t.setTextSize(t.getTextSize() * 14 / 16); }

                @Override
                public void updateMeasureState(android.text.TextPaint t) { updateDrawState(t); }
            }, start, b.length(), 0);
        }
        s.setText(b);
        s.setTextSize(16);
        s.setTextColor(p.text);
        s.setTypeface(REGULAR);
        s.setLineSpacing(0, 1.12f);
        s.setSwitchPadding(dp(16));
        s.setMinHeight(dp(52));
        s.setSplitTrack(false);
        s.setShowText(false);
        s.setTextOn("");
        s.setTextOff("");
        GradientDrawable on1 = shape(p.accent, 16), off = shape(p.track, 16);
        on1.setSize(dp(52), dp(32));
        off.setSize(dp(52), dp(32));
        s.setTrackDrawable(states(on1, off));
        s.setThumbDrawable(states(thumb(p.onAccent), thumb(p.dark ? p.sub : 0xFFFFFFFF)));
        s.setBackground(null);
        s.setChecked(on);
        s.setOnCheckedChangeListener(changed);
        return s;
    }

    private Drawable thumb(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        // The see-through edge keeps the knob smaller than its track.
        g.setStroke(dp(8), Color.TRANSPARENT);
        g.setSize(dp(32), dp(32));
        return g;
    }

    private Drawable states(Drawable checked, Drawable normal) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_checked}, checked);
        s.addState(new int[]{}, normal);
        return s;
    }

    interface Pick { void at(int index); }

    /** A row of options where exactly one is chosen. */
    LinearLayout choices(String[] labels, int selected, Pick pick) {
        LinearLayout box = row();
        box.setBackground(shape(p.field, 14));
        box.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView t = text(labels[i], 15, p.sub, MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
            t.setAutoSizeTextTypeUniformWithConfiguration(10, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            t.setPadding(dp(4), 0, dp(4), 0);
            button(t, null, () -> {
                select(box, index);
                pick.at(index);
            });
            role(t, android.widget.RadioButton.class.getName());
            box.addView(t, new LinearLayout.LayoutParams(0, dp(46), 1));
        }
        select(box, selected);
        return box;
    }

    void select(LinearLayout box, int index) {
        for (int i = 0; i < box.getChildCount(); i++) {
            TextView t = (TextView) box.getChildAt(i);
            boolean on = i == index;
            t.setSelected(on);
            t.setTextColor(on ? p.onAccent : p.sub);
            t.setBackground(ripple(on ? shape(p.accent, 11) : null, 11));
        }
    }

    View divider() {
        View v = new View(c);
        v.setBackgroundColor(p.line);
        v.setLayoutParams(lp(MATCH, Math.max(1, dp(1))));
        return v;
    }

    /** Keeps lines readable on tablets and in landscape. */
    static final class Centered extends FrameLayout {
        private final int max;

        Centered(Context c, View child, int max) {
            super(c);
            this.max = max;
            addView(child, new LayoutParams(MATCH, MATCH, Gravity.CENTER_HORIZONTAL));
        }

        @Override
        protected void onMeasure(int w, int h) {
            View child = getChildAt(0);
            child.getLayoutParams().width = Math.min(max, MeasureSpec.getSize(w));
            super.onMeasure(w, h);
        }
    }

    static String effort(double weight) { return Calc.format(weight) + " effort"; }

    static String describe(Task t) {
        return effort(t.weight) + (t.parts > 1 ? "  ·  " + t.parts + " parts" : "");
    }

    static String count(int n) { return n == 1 ? "1 task" : n + " tasks"; }
}
