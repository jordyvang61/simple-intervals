package app.intervals;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.util.Log;

/** Chimes, generated in code. They use media volume and briefly lower other audio instead of stopping it. */
final class Sounds {
    private static final int RATE = 44100;
    // Each interval in a round has its own pitch, so you can tell them apart without looking.
    private static final double[] PITCH = {880, 523.25, 698.46, 587.33};

    private final AudioTrack[] chimes = new AudioTrack[PITCH.length];
    private final AudioTrack beep, finish;
    private final AudioManager manager;
    private final AudioFocusRequest focus;
    private final Handler handler;
    private final Runnable unduck;

    Sounds(Context c, Handler h) {
        handler = h;
        for (int i = 0; i < PITCH.length; i++) chimes[i] = track(1.0, 0, PITCH[i]);
        beep = track(0.12, 0, 1046.5);
        finish = track(1.9, 0.22, 523.25, 659.25, 783.99, 1046.5);
        manager = c.getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes()).build();
        unduck = () -> manager.abandonAudioFocusRequest(focus);
    }

    void chime(int look) { play(chimes[look], 1200); }
    void beep() { play(beep, 1300); }      // long enough to stay ducked until the next beep
    void finish() { play(finish, 2100); }

    void release() {
        manager.abandonAudioFocusRequest(focus);
        for (AudioTrack t : chimes) if (t != null) t.release();
        if (beep != null) beep.release();
        if (finish != null) finish.release();
    }

    /** A sound problem must never end the session: timing, screen and vibration carry on. */
    private void play(AudioTrack t, long duckMs) {
        if (t == null) return;
        handler.removeCallbacks(unduck);
        manager.requestAudioFocus(focus);
        try {
            t.stop();
            t.reloadStaticData();
            t.play();
        } catch (IllegalStateException e) {
            Log.w("Intervals", "sound failed", e);
        }
        handler.postDelayed(unduck, duckMs);
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    }

    /** Bell-like notes, each starting `gap` seconds after the previous one. */
    private static AudioTrack track(double seconds, double gap, double... notes) {
        int n = (int) (seconds * RATE);
        double[] mix = new double[n];
        for (int k = 0; k < notes.length; k++) {
            int from = (int) (k * gap * RATE);
            double length = (n - from) / (double) RATE;
            for (int i = from; i < n; i++) {
                double t = (i - from) / (double) RATE;
                double w = 2 * Math.PI * notes[k] * t;
                double envelope = Math.min(1, t / 0.004) * Math.exp(-4.5 * t / length)
                        * Math.min(1, (length - t) / 0.01);
                mix[i] += envelope * (Math.sin(w) + 0.4 * Math.sin(2 * w) + 0.2 * Math.sin(3 * w));
            }
        }
        double peak = 0;
        for (double v : mix) peak = Math.max(peak, Math.abs(v));
        short[] pcm = new short[n];
        for (int i = 0; i < n; i++) pcm[i] = (short) (mix[i] / peak * 0.9 * Short.MAX_VALUE);
        try {
            AudioTrack t = new AudioTrack.Builder().setAudioAttributes(attributes())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build();
            t.write(pcm, 0, n);
            return t;
        } catch (RuntimeException e) {
            Log.w("Intervals", "sound unavailable", e);
            return null;
        }
    }
}
