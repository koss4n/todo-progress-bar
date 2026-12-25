package app.tally.tasks;

import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A panel that slides up from the bottom. Subclasses fill {@link #content} and {@link #footer}. */
abstract class Sheet extends FrameLayout {
    final MainActivity a;
    final Ui ui;
    final Palette p;
    final Store store;
    final LinearLayout content, footer;
    final ScrollView scroll;
    private final LinearLayout panel;
    private final View scrim;
    private boolean closing;

    Sheet(MainActivity a, String title) {
        super(a);
        this.a = a;
        ui = a.ui;
        p = ui.p;
        store = a.store;

        scrim = new View(a);
        scrim.setBackgroundColor(p.dark ? 0x99000000 : 0x66101614);
        scrim.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        scrim.setOnClickListener(v -> close());
        addView(scrim, new LayoutParams(Ui.MATCH, Ui.MATCH));

        int max = ui.dp(560);
        panel = new LinearLayout(a) {
            @Override
            protected void onMeasure(int w, int h) {
                int width = Math.min(max, MeasureSpec.getSize(w));
                super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(h), MeasureSpec.AT_MOST));
            }
        };
        panel.setOrientation(LinearLayout.VERTICAL);
        float r = ui.dp(26);
        android.graphics.drawable.GradientDrawable back = ui.shape(p.surface, 0);
        back.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        panel.setBackground(back);
        panel.setClickable(true);
        if (android.os.Build.VERSION.SDK_INT >= 28) panel.setAccessibilityPaneTitle(title);

        LinearLayout head = ui.row();
        head.setPadding(ui.dp(24), ui.dp(14), ui.dp(12), ui.dp(4));
        TextView t = ui.oneLine(ui.text(title, 20, p.text, Ui.MEDIUM));
        ui.heading(t);
        head.addView(t, ui.fill());
        head.addView(ui.icon(R.drawable.ic_close, p.sub, "Close", this::close), ui.lp(ui.dp(48), ui.dp(48)));
        panel.addView(head);

        content = ui.column();
        content.setPadding(ui.dp(24), ui.dp(4), ui.dp(24), ui.dp(16));
        content.setClipToPadding(false);
        scroll = new ScrollView(a);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content);
        panel.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP, 1));

        footer = ui.row();
        footer.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(16));
        footer.setVisibility(GONE);
        panel.addView(footer);

        addView(panel, new LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    }

    void insets(int left, int top, int right, int bottom, int keyboard) {
        LayoutParams l = (LayoutParams) panel.getLayoutParams();
        l.topMargin = top + ui.dp(20);
        l.leftMargin = left;
        l.rightMargin = right;
        l.bottomMargin = Math.max(0, keyboard);
        panel.setLayoutParams(l);
        panel.setPadding(0, 0, 0, keyboard > 0 ? 0 : bottom);
    }

    void open(boolean animate) {
        if (!animate) return;
        scrim.setAlpha(0);
        scrim.animate().alpha(1).setDuration(200);
        panel.setTranslationY(ui.dp(480));
        panel.animate().translationY(0).setDuration(280).setInterpolator(new DecelerateInterpolator(2));
    }

    void close() {
        if (closing) return;
        closing = true;
        a.hideKeyboard();
        a.sheetClosing(this);
        scrim.setClickable(false);
        scrim.animate().alpha(0).setDuration(180);
        panel.animate().translationY(panel.getHeight()).setDuration(200).withEndAction(() -> a.sheetClosed(this));
    }

    /** Called when the stored data was replaced underneath the sheet, for example by Undo. */
    void reload() {}
}
