package app.intervals;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What to run. Position is always computed from elapsed time, so it cannot drift. No Android code here. */
final class Plan {
    static final class Step {
        final String name;      // empty = named by its position
        final int seconds;
        Step(String name, int seconds) { this.name = name; this.seconds = seconds; }
    }

    static final class Position {
        boolean done;
        int step;
        long round;          // from 0
        long stepLeftMs;     // until the next change, or the end if that comes first
        long totalLeftMs;    // -1 when running forever
    }

    final List<Step> steps = new ArrayList<>();
    int limitSeconds;        // 0 = run until stopped

    String name(int step) {
        String own = steps.get(step).name;
        return own.isEmpty() ? autoName(step) : own;
    }

    static String autoName(int step) { return "Interval " + (step + 1); }

    int cycleSeconds() {
        int sum = 0;
        for (Step s : steps) sum += s.seconds;
        return sum;
    }

    Position at(long elapsedMs) {
        Position p = new Position();
        long limit = limitSeconds * 1000L;
        if (limit > 0 && elapsedMs >= limit) {
            p.done = true;
            return p;
        }
        long cycle = cycleSeconds() * 1000L;
        p.round = elapsedMs / cycle;
        long into = elapsedMs % cycle;
        while (into >= steps.get(p.step).seconds * 1000L) {
            into -= steps.get(p.step).seconds * 1000L;
            p.step++;
        }
        p.stepLeftMs = steps.get(p.step).seconds * 1000L - into;
        p.totalLeftMs = limit > 0 ? limit - elapsedMs : -1;
        if (limit > 0) p.stepLeftMs = Math.min(p.stepLeftMs, p.totalLeftMs);
        return p;
    }

    /** Length of the interval after p, allowing for the end. Only meaningful if p is not the last. */
    long nextMs(Position p) {
        long full = steps.get((p.step + 1) % steps.size()).seconds * 1000L;
        return limitSeconds > 0 ? Math.min(full, p.totalLeftMs - p.stepLeftMs) : full;
    }

    /** Which of the 4 colours and chimes an interval uses. Neighbours, including last and first, always differ
     *  and are never blue and violet (1 and 3), which are the hardest to tell apart. */
    static int look(int step, int count) {
        return step > 0 && step == count - 1 && step % 4 == 0 ? 2 : step % 4;
    }

    /** Rounds up, so a fresh minute reads 1:00 and zero is never shown early. */
    static String clock(long ms) {
        long s = (ms + 999) / 1000;
        if (s >= 3600) return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
