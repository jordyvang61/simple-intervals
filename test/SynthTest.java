package app.intervals;

/** Every sound must be audible, never distort, and start and end in silence so that it cannot click. */
public class SynthTest {
    public static void main(String[] a) {
        for (int set = 0; set < Synth.SETS.length; set++) for (int s = 0; s < Synth.COUNT; s++) {
            short[] pcm = Synth.render(set, s);
            int peak = 0;
            for (short v : pcm) peak = Math.max(peak, Math.abs(v));
            String what = Synth.SETS[set] + " sound " + s;
            if (peak < 3000 || peak > 32000) throw new AssertionError(what + " peaks at " + peak);
            // 1% leaves room for the first grain of Wood's knock
            if (Math.abs(pcm[0]) > 330 || Math.abs(pcm[pcm.length - 1]) > 60) throw new AssertionError(what + " clicks");
        }
        System.out.println("Sound tests passed");
    }
}