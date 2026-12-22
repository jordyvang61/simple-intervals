package app.intervals;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.util.Log;

/** Plays one set of sounds. They use media volume and briefly lower other audio instead of stopping it. */
final class Sounds {
    private static final short[][][] CACHE = new short[Synth.SETS.length][][];

    final int set;
    private final AudioTrack[] tracks = new AudioTrack[Synth.COUNT];
    private final AudioManager manager;
    private final AudioFocusRequest focus;
    private final Handler handler;
    private final Runnable unduck;

    Sounds(Context c, Handler h, int set) {
        this.set = set;
        handler = h;
        short[][] pcm = pcm(set);
        for (int i = 0; i < tracks.length; i++) tracks[i] = track(pcm[i]);
        manager = c.getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes()).build();
        unduck = () -> manager.abandonAudioFocusRequest(focus);
    }

    /** Makes the sounds ahead of time in the background, so that Start never has to wait for them. */
    static void prepare(int set) { new Thread(() -> pcm(set)).start(); }

    private static short[][] pcm(int set) {
        synchronized (CACHE) {
            if (CACHE[set] == null) {
                short[][] all = new short[Synth.COUNT][];
                for (int i = 0; i < all.length; i++) all[i] = Synth.render(set, i);
                CACHE[set] = all;
            }
            return CACHE[set];
        }
    }

    void chime(int look) { play(Synth.CHIME + look, 1, 1200); }

    /** Each beep is a little louder than the one before. Ducks long enough to reach the next one. */
    void beep(int secondsLeft) { play(Synth.BEEP, 1.15f - .15f * secondsLeft, 1300); }

    void pause() { hush(); play(Synth.PAUSE, 1, 600); }
    void stop() { hush(); play(Synth.STOP, 1, 900); }

    void resume() { play(Synth.RESUME, 1, 600); }
    void finish() { play(Synth.FINISH, 1, 3000); }

    void release() {
        handler.removeCallbacks(unduck);
        manager.abandonAudioFocusRequest(focus);
        for (AudioTrack t : tracks) if (t != null) t.release();
    }

    /** A sound problem must never end the session: timing, screen and vibration carry on. */
    private void play(int sound, float volume, long duckMs) {
        AudioTrack t = tracks[sound];
        if (t == null) return;
        handler.removeCallbacks(unduck);
        manager.requestAudioFocus(focus);
        try {
            t.stop();
            t.reloadStaticData();
            t.setVolume(volume);
            t.play();
        } catch (IllegalStateException e) {
            Log.w("Intervals", "sound failed", e);
        }
        handler.postDelayed(unduck, duckMs);
    }

    /** Ends whatever is still ringing. */
    private void hush() {
        for (AudioTrack t : tracks) {
            try {
                if (t != null) t.stop();
            } catch (IllegalStateException e) {
                Log.w("Intervals", "sound failed", e);
            }
        }
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    }

    private static AudioTrack track(short[] pcm) {
        try {
            AudioTrack t = new AudioTrack.Builder().setAudioAttributes(attributes())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(Synth.RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length * 2).build();
            t.write(pcm, 0, pcm.length);
            return t;
        } catch (RuntimeException e) {
            Log.w("Intervals", "sound unavailable", e);
            return null;
        }
    }
}
