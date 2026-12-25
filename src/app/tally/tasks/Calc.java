package app.tally.tasks;

import java.text.DecimalFormat;
import java.util.List;

/** All the weight arithmetic. Everything runs on plain numbers. */
final class Calc {
    static final double DEFAULT_WEIGHT = 10;
    static final double MIN_WEIGHT = 0.1;
    static final double MAX_WEIGHT = 99999;

    private Calc() {}

    static double total(List<Task> tasks) {
        double sum = 0;
        for (Task t : tasks) sum += t.weight;
        return sum;
    }

    static double finished(List<Task> tasks) {
        double sum = 0;
        for (Task t : tasks) sum += t.weight * t.fraction();
        return sum;
    }

    static int doneCount(List<Task> tasks) {
        int n = 0;
        for (Task t : tasks) if (t.isDone()) n++;
        return n;
    }

    /** Finished share of the day, 0 to 1. */
    static double progress(List<Task> tasks) {
        if (tasks.isEmpty()) return 0;
        if (doneCount(tasks) == tasks.size()) return 1;
        return finished(tasks) / total(tasks);
    }

    /** Whole percent, rounded down so that 100 only shows when everything is finished. */
    static int percent(List<Task> tasks) {
        double p = progress(tasks);
        if (p >= 1) return 100;
        return Math.min(99, (int) Math.floor(p * 100 + 1e-9));
    }

    /**
     * The number a task needs so that it makes up {@code percent} of the day once it sits next to
     * tasks weighing {@code others}. With nothing to compare to, the default weight is used.
     */
    static double weightFor(double percent, double others) {
        if (others <= 0) return DEFAULT_WEIGHT;
        double p = Math.max(0.1, Math.min(99.9, percent));
        return p / (100 - p) * others;
    }

    static double share(double weight, double others) {
        return 100 * weight / (weight + others);
    }

    static double clamp(double weight) {
        return Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, weight));
    }

    static String format(double v) {
        return new DecimalFormat(v < 1 ? "0.##" : "0.#").format(v);
    }

    /** Accepts both 2.5 and 2,5. Returns -1 when the text is not a usable number. */
    static double parse(String s) {
        try {
            double v = Double.parseDouble(s.trim().replace(',', '.'));
            return v > 0 && v < Double.MAX_VALUE ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
