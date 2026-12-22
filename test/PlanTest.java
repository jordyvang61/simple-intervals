package app.intervals;

public class PlanTest {
    static void eq(Object want, Object got, String what) {
        if (!want.equals(got)) throw new AssertionError(what + ": want " + want + ", got " + got);
    }
    public static void main(String[] a) {
        Plan p = new Plan();
        p.steps.add(new Plan.Step("Work", 60));
        p.steps.add(new Plan.Step("Rest", 120));
        p.limitSeconds = 1200;
        Plan names = new Plan();
        for (String n : new String[]{"", "Skip rope", ""}) names.steps.add(new Plan.Step(n, 60));
        eq("Interval 1", names.name(0), "automatic name");
        eq("Skip rope", names.name(1), "own name");
        names.steps.remove(0);
        eq("Interval 2", names.name(1), "automatic names follow the order");
        eq(0, p.at(0).step, "start");
        eq(60000L, p.at(0).stepLeftMs, "first length");
        eq(0, p.at(59999).step, "just before change");
        eq(1, p.at(60000).step, "at change");
        eq(120000L, p.at(60000).stepLeftMs, "rest length");
        eq(1L, p.at(180000).round, "second round");
        eq(0, p.at(180000).step, "wraps to work");
        // 20 min = 6 rounds of 3 min, then 1 min work and 1 min of a 2 min rest
        eq(60000L, p.at(1140000).stepLeftMs, "last step cut short");
        eq(false, p.at(1199999).done, "not done early");
        eq(true, p.at(1200000).done, "done on time");
        eq(120000L, p.nextMs(p.at(0)), "next is a full rest");
        eq(60000L, p.nextMs(p.at(1080000)), "next rest is cut short by the limit");
        p.limitSeconds = 0;
        eq(120000L, p.nextMs(p.at(1080000)), "next when forever");
        for (int n = 2; n < 60; n++) for (int i = 0; i < n; i++) {
            int x = Plan.look(i, n), y = Plan.look((i + 1) % n, n);
            if (x == y || x + y == 4 && x != 2) throw new AssertionError("looks too alike: " + i + " of " + n);
        }
        // Random plans: intervals follow in order, none is skipped or empty, and the total is exact.
        java.util.Random r = new java.util.Random(1);
        for (int k = 0; k < 300; k++) {
            Plan q = new Plan();
            int n = 1 + r.nextInt(12);
            for (int i = 0; i < n; i++) q.steps.add(new Plan.Step("s", 1 + r.nextInt(90)));
            q.limitSeconds = 1 + r.nextInt(3000);
            long t = 0, change = 0;
            while (!q.at(t).done) {
                Plan.Position x = q.at(t);
                eq(change++, x.round * n + x.step, "interval order");
                if (x.stepLeftMs <= 0) throw new AssertionError("empty interval");
                eq(x.step, q.at(t + x.stepLeftMs - 1).step, "same interval until its end");
                t += x.stepLeftMs;
            }
            eq(q.limitSeconds * 1000L, t, "exact total");
        }
        eq(false, p.at(1000L * 3600 * 100).done, "forever");
        eq(-1L, p.at(5).totalLeftMs, "no total when forever");
        eq("1:00", Plan.clock(60000), "clock");
        eq("1:00", Plan.clock(59001), "clock rounds up");
        eq("0:59", Plan.clock(59000), "clock");
        eq("1:00:00", Plan.clock(3600000), "clock hour");
        System.out.println("Plan tests passed");
    }
}
