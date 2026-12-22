package app.intervals;

import java.util.Arrays;

/**
 * Makes every sound from sine waves. The four sets play the same tunes in the same room; only the material differs:
 * which overtones there are, and how long they ring. No Android code here.
 */
final class Synth {
    static final int RATE = 44100;
    static final String[] SETS = {"Wood", "Glass", "Water", "Steel"};
    static final int BEEP = 0, CHIME = 1, PAUSE = 5, RESUME = 6, FINISH = 7, STOP = 8, COUNT = 9;   // CHIME is the first of 4

    // {ratio to the note, loudness, seconds to fade to about a third, where in its wave it starts}
    private static final double[][][] PARTIALS = {
        {{1, 1, .27, 0}, {2, .14, .14, 0}, {4, .26, .06, 0}, {10, .025, .018, 0}},
        {{1, 1, .75, 0}, {1.002, .3, .75, 0}, {2, .20, .40, 0}, {3, .05, .20, 0}},
        {{1, 1, .13, 0}, {2, .16, .06, 0}, {3, .04, .03, 0}},
        {{1, .85, .38, 0}, {2, .60, .27, 0}, {3, .30, .15, 3.1}, {4, .10, .07, 0}},
    };
    private static final double[] ATTACK = {.003, .007, .003, .003};
    private static final double[] KNOCK = {.02, 0, 0, 0};            // the mallet touching the wood
    private static final double[] LONG = {1, 1.5, .9, 1};
    private static final double[] GLOW = {1, 1, 1.5, 1};             // extra ring for the finish
    private static final double SWOOP = .30, SWOOP_SECONDS = .006;   // water only
    private static final double ROOM = .11;

    // Named as if in C, then raised three semitones: high enough for a phone speaker, still mellow.
    private static final double UP = Math.pow(2, 3 / 12.0);
    private static final double C5 = 523.25 * UP, E5 = 659.25 * UP, G5 = 783.99 * UP, A5 = 880 * UP,
            C6 = 1046.5 * UP, E6 = 1318.5 * UP;

    private static final double[] SECONDS = {.32, 1.3, 1.3, 1.3, 1.4, .45, .45, 3, .75};
    // {start, pitch, loudness, length}. The beeps sit on G, which pulls towards the C that follows.
    private static final double[][][] SCORE = {
        {{0, G5, .8, .45}},
        {{0, G5, .6, .7}, {.10, C6, 1, 1}},                          // steps up
        {{0, G5, .6, .7}, {.12, C5, 1, 1.15}},                       // settles down
        {{0, E5, .9, .6}, {.15, E5, 1, 1}, {.15, E6, .3, .6}},       // double tap
        {{0, G5, .8, .6}, {.11, E5, .8, .6}, {.22, G5, 1, 1}},       // dips and returns
        {{0, A5, .30, .35}, {.09, E5, .34, .45}},
        {{0, E5, .30, .35}, {.09, A5, .34, .45}},
        {{0, G5, .7, .7}, {.14, C6, .75, .7}, {.28, E6, .7, .7},
            {.50, C5, .8, 2}, {.50, E5, .5, 2}, {.50, G5, .5, 2}, {.50, C6, .6, 1.8}},
        {{0, G5, .30, .35}, {.09, E5, .30, .35}, {.18, C5, .36, .65}},
    };
    // Measured, so that sounds are balanced within a set. Glass and Water are softer and Steel is stronger on purpose.
    private static final double[][] LEVEL = {
        {0.4615, 0.4363, 0.6606, 0.6432, 0.4765, 0.5838, 0.5001, 0.321, 0.7368},
        {0.2416, 0.2561, 0.3841, 0.3736, 0.249, 0.2789, 0.245, 0.1555, 0.3524},
        {0.4884, 0.4242, 0.6683, 0.5321, 0.5036, 0.674, 0.5771, 0.2849, 0.8126},
        {0.4608, 0.4706, 0.5848, 0.5226, 0.4801, 0.574, 0.5151, 0.2868, 0.6359},
    };

    static short[] render(int set, int sound) {
        double[] out = new double[(int) Math.round(SECONDS[sound] * LONG[set] * RATE)];
        double glow = sound == FINISH ? GLOW[set] : 1;
        for (double[] n : SCORE[sound]) addNote(out, n[0], n[1], n[2], n[3] * glow, set);
        addRoom(out);
        int fade = (int) (out.length * .3);
        for (int i = 0; i < fade; i++) out[out.length - 1 - i] *= .5 - .5 * Math.cos(Math.PI * i / fade);
        short[] pcm = new short[out.length];
        for (int i = 0; i < pcm.length; i++) {
            pcm[i] = (short) Math.round(Math.max(-1, Math.min(1, out[i] * LEVEL[set][sound])) * Short.MAX_VALUE);
        }
        return pcm;
    }

    private static void addNote(double[] out, double at, double pitch, double gain, double stretch, int set) {
        int from = (int) Math.round(at * RATE);
        double attack = ATTACK[set];
        boolean swoop = set == 2;
        for (double[] p : PARTIALS[set]) {
            if (pitch * p[0] > 15000) continue;
            double phase = p[3], step = 2 * Math.PI * pitch * p[0] / RATE;
            double level = gain * p[1], fade = Math.exp(-1 / (p[2] * stretch * RATE));
            for (int i = from; i < out.length && level > 1e-6; i++, level *= fade) {
                double t = (i - from) / (double) RATE;
                phase += swoop ? step * (1 - SWOOP * Math.exp(-t / SWOOP_SECONDS)) : step;
                out[i] += level * (t < attack ? .5 - .5 * Math.cos(Math.PI * t / attack) : 1) * Math.sin(phase);
            }
        }
        if (KNOCK[set] == 0) return;
        long seed = 7;
        double low = 0;
        for (int i = from; i < Math.min(out.length, from + RATE * .03); i++) {
            seed = seed * 16807 % 2147483647;
            low += .25 * (seed / 1073741823.5 - 1 - low);
            out[i] += gain * KNOCK[set] * 3 * low * Math.exp(-(i - from) / (double) RATE / .005);
        }
    }

    /** A little echo, the same for every set, as if they were all recorded in one room. */
    private static void addRoom(double[] out) {
        double[] dry = Arrays.copyOf(out, out.length);
        double[][] walls = {{.0297, .55}, {.0371, .52}, {.0411, .50}, {.0437, .47}};
        for (double[] w : walls) {
            double[] line = new double[(int) Math.round(w[0] * RATE)];
            double low = 0;
            for (int i = 0, k = 0; i < out.length; i++) {
                double y = line[k];
                low += .35 * (y - low);
                line[k] = dry[i] + low * w[1];
                out[i] += ROOM * y * .5;
                if (++k == line.length) k = 0;
            }
        }
    }
}
