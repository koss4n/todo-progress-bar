package app.tally.tasks;

import android.content.Context;
import android.content.res.Configuration;

/** The colours for one combination of theme and accent. */
final class Palette {
    static final String[] NAMES = {"Pine", "Ocean", "Plum", "Clay", "Honey", "Graphite"};
    static final int[] LIGHT = {0xFF2F6B4F, 0xFF1F5F8B, 0xFF7A3B69, 0xFFA2492B, 0xFF86600A, 0xFF2B2F33};
    static final int[] DARK = {0xFF8CCBA8, 0xFF8DC3EA, 0xFFDFA3CE, 0xFFF0A98E, 0xFFE9C46A, 0xFFE3E5E7};

    final boolean dark;
    final int bg, surface, field, text, sub, line, accent, onAccent, track;

    private Palette(int index, boolean dark, boolean black) {
        int i = index >= 0 && index < NAMES.length ? index : 0;
        this.dark = dark;
        accent = dark ? DARK[i] : LIGHT[i];
        if (dark) {
            bg = black ? 0xFF000000 : mix(0xFF131516, accent, .035f);
            surface = black ? 0xFF111213 : mix(0xFF1C1E20, accent, .045f);
            field = mix(surface, accent, .09f);
            text = mix(0xFFF1F2F3, accent, .05f);
            sub = mix(0xFFA6ABAE, accent, .08f);
            line = mix(surface, 0xFFFFFFFF, .09f);
            track = mix(surface, accent, .20f);
            onAccent = mix(0xFF101213, accent, .10f);
        } else {
            bg = mix(0xFFFAFBFB, accent, .02f);
            surface = 0xFFFFFFFF;
            field = mix(0xFFFFFFFF, accent, .065f);
            text = mix(0xFF17191B, accent, .06f);
            sub = mix(0xFF5C6266, accent, .10f);
            line = mix(0xFFFFFFFF, accent, .13f);
            track = mix(0xFFFFFFFF, accent, .17f);
            onAccent = 0xFFFFFFFF;
        }
    }

    static Palette of(int index, boolean dark, boolean black) { return new Palette(index, dark, black); }

    static Palette current(Context c, Store s) {
        boolean dark = s.mode == Store.MODE_SYSTEM ? systemDark(c) : s.mode != Store.MODE_LIGHT;
        return new Palette(s.palette, dark, s.mode == Store.MODE_BLACK);
    }

    static boolean systemDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static int mix(int a, int b, float t) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = (a >> shift) & 255, y = (b >> shift) & 255;
            out |= Math.round(x + (y - x) * t) << shift;
        }
        return out;
    }

    static int alpha(int color, float a) { return (color & 0xFFFFFF) | (Math.round(255 * a) << 24); }
}
