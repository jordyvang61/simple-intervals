package app.intervals;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

/** Runs the timer. A foreground service with a wake lock, so it keeps time with the screen off. */
public class TimerService extends Service {
    private static final int LEAD_IN_MS = 5000, TEN_MINUTES = 600000;
    private static final String CHANNEL = "timer", PAUSE = "pause", STOP = "stop", RESUME = "resume";

    /** The current session, read by the activity on the main thread. Null when there is none. */
    static TimerService current;

    Plan plan;
    boolean paused, finished;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tick;
    private Settings settings;
    private Sounds sounds;
    private PowerManager.WakeLock wakeLock;
    private long base;            // elapsedRealtime at which the first interval starts
    private long pausedAt;        // elapsed ms when paused
    private long lastChange;      // which interval was last announced
    private long lastBeep;
    private long toggledAt;
    private int lastWidths;       // see widths()

    static void start(Context c) { c.startForegroundService(new Intent(c, TimerService.class)); }

    static void resume(Context c) {
        c.startForegroundService(new Intent(c, TimerService.class).setAction(RESUME));
    }

    // ---- Picking up a session after Android has killed the app ----

    private static SharedPreferences saved(Context c) { return c.getSharedPreferences("session", MODE_PRIVATE); }

    /** The clock the session is measured against restarts with the phone, so each boot is told apart. */
    private static int boot(Context c) {
        return android.provider.Settings.Global.getInt(c.getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT, 0);
    }

    static boolean canResume(Context c) {
        SharedPreferences s = saved(c);
        if (s.getInt("boot", -1) != boot(c)) return false;
        if (Build.VERSION.SDK_INT >= 30) {     // someone who force-stopped the app wants the timer gone
            List<ApplicationExitInfo> exits = c.getSystemService(ActivityManager.class)
                    .getHistoricalProcessExitReasons(null, s.getInt("pid", 0), 1);
            if (!exits.isEmpty() && exits.get(0).getReason() == ApplicationExitInfo.REASON_USER_REQUESTED) {
                return false;
            }
        }
        long now = s.getBoolean("paused", false) ? s.getLong("pausedAt", 0)
                : SystemClock.elapsedRealtime() - s.getLong("base", 0);
        return now < 0 || !Settings.load(c).plan.at(now).done;
    }

    private void save() {
        saved(this).edit().putInt("boot", boot(this)).putInt("pid", android.os.Process.myPid())
                .putLong("base", base).putLong("pausedAt", pausedAt).putBoolean("paused", paused).apply();
    }

    private void forget() { saved(this).edit().clear().commit(); }

    /** Negative during the get-ready countdown. */
    long elapsed() { return paused ? pausedAt : SystemClock.elapsedRealtime() - base; }

    @Override public void onCreate() {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Running timer", NotificationManager.IMPORTANCE_LOW));
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "intervals:timer");
        wakeLock.setReferenceCounted(false);
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        String action = intent == null ? null : intent.getAction();
        boolean button = PAUSE.equals(action) || STOP.equals(action);
        if (button && plan != null && SystemClock.elapsedRealtime() - toggledAt < 600) {
            return START_NOT_STICKY;          // a double tap must not undo the first one
        } else if (PAUSE.equals(action)) {
            if (current == this) togglePause(); else stopSelf();
        } else if (STOP.equals(action)) {
            end();
        } else if (current == this && !finished) {
            startForeground(1, notification());    // a second Start must not reset a running session
        } else if (intent != null) {
            begin(RESUME.equals(action));
        } else if (canResume(this)) {              // Android has restarted the service by itself
            try {
                begin(true);
            } catch (IllegalStateException e) {    // not allowed from the background; opening the app will do it
                Log.w("Intervals", "cannot resume yet", e);
                handler.removeCallbacksAndMessages(null);
                current = null;
                wakeLock.release();
                save();
                stopSelf();
            }
        } else {
            stopSelf();
        }
        return current == this && !finished ? START_STICKY : START_NOT_STICKY;
    }

    private void begin(boolean resume) {
        handler.removeCallbacksAndMessages(null);
        settings = Settings.load(this);
        if (sounds != null) sounds.release();
        sounds = new Sounds(this, handler, settings.sound);
        plan = settings.plan;
        paused = finished = false;
        lastChange = lastBeep = -1;
        base = SystemClock.elapsedRealtime() + (settings.leadIn ? LEAD_IN_MS : 0);
        if (resume) {
            SharedPreferences s = saved(this);
            base = s.getLong("base", base);
            pausedAt = s.getLong("pausedAt", 0);
            paused = s.getBoolean("paused", false);
            long now = elapsed();
            Plan.Position p = plan.at(Math.max(0, now));
            if (now >= 0 && !p.done) lastChange = p.round * plan.steps.size() + p.step;   // no chime half way
            Log.i("Intervals", "resumed at " + now + " ms");
        }
        forget();            // so a session that crashes the app cannot do so again and again
        current = this;
        startForeground(1, notification());
        if (!paused) {
            wakeLock.acquire();
            tick();
        }
        if (!finished) save();
    }

    /** Runs on every whole second of the countdown. */
    private void tick() {
        long now = elapsed(), left;
        boolean countdown = settings.beeps;
        if (now < 0) {
            left = -now;
        } else {
            Plan.Position p = plan.at(now);
            if (p.done) {
                finish();
                return;
            }
            left = p.stepLeftMs;
            // Skipped on very short intervals, where it would be constant beeping.
            countdown &= plan.steps.get(p.step).seconds > 5;
            long change = p.round * plan.steps.size() + p.step;
            if (change != lastChange) {
                lastChange = change;
                lastBeep = -1;
                Log.i("Intervals", "change to " + p.step + " at " + now + " ms");
                sounds.chime(Plan.look(p.step, plan.steps.size()));
                buzz(400);
                notifyState();
            } else if (widths(p, now) != lastWidths) {
                notifyState();
            }
        }
        long second = (left + 999) / 1000;
        if (countdown && second <= 3 && second != lastBeep) {
            lastBeep = second;
            sounds.beep((int) second);
        }
        long wait = left % 1000;
        handler.postDelayed(tick, wait == 0 ? 1000 : wait);
    }

    void togglePause() {
        if (finished) return;
        toggledAt = SystemClock.elapsedRealtime();
        if (paused) {
            base = SystemClock.elapsedRealtime() - pausedAt;
            paused = false;
            wakeLock.acquire();
            sounds.resume();
            tick();
        } else {
            pausedAt = elapsed();
            paused = true;
            handler.removeCallbacks(tick);
            sounds.pause();
            wakeLock.acquire(1500);      // lets the sound end, then releases itself
        }
        save();
        buzz(80);        // so a stray touch in a pocket is noticed
        notifyState();
    }

    private void finish() {
        finished = true;
        forget();
        Log.i("Intervals", "finished at " + elapsed() + " ms");
        notifyState();
        sounds.finish();
        buzz(1200);
        handler.postDelayed(() -> {                  // let the sound play out
            stopForeground(STOP_FOREGROUND_DETACH);  // "Finished" stays until tapped or swiped away
            notifyState();
            stopSelf();
        }, 4700);
    }

    static void clearNotification(Context c) { c.getSystemService(NotificationManager.class).cancel(1); }

    /** Ends the session and returns the activity to the setup screen. */
    void end() {
        boolean stopped = current == this && !finished;    // rather than tapping Done
        current = null;
        forget();
        if (stopped) {
            handler.removeCallbacksAndMessages(null);
            stopForeground(STOP_FOREGROUND_REMOVE);
            wakeLock.acquire(1500);
            sounds.stop();
            handler.postDelayed(this::stopSelf, 1200);     // let the sound play out; a new Start cancels this
        } else {
            stopSelf();
        }
        clearNotification(this);
    }

    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (sounds != null) sounds.release();
        wakeLock.release();
        if (!finished && current == this) current = null;   // a finished session stays for the "Finished" screen
    }

    private void buzz(long ms) {
        if (!settings.vibrate) return;
        getSystemService(Vibrator.class).vibrate(
                VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
    }

    private void notifyState() {
        getSystemService(NotificationManager.class).notify(1, notification());
    }

    private Notification notification() {
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat).setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setStyle(new Notification.DecoratedCustomViewStyle())
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        if (finished) {
            // Android only allows a full colour background while the timer is running.
            RemoteViews v = new RemoteViews(getPackageName(), R.layout.note_finished);
            String total = Plan.clock(plan.limitSeconds * 1000L);
            v.setTextViewText(R.id.clock, total);
            return b.setContentTitle("Finished").setContentText(total).setCustomContentView(v)
                    .setAutoCancel(true).build();
        }
        long now = elapsed();
        boolean ready = now < 0;
        Plan.Position p = plan.at(Math.max(0, now));
        lastWidths = widths(p, now);
        String name = ready ? "Get ready" : plan.name(p.step), title = paused ? "Paused" : name;
        long left = ready ? -now : p.stepLeftMs;

        RemoteViews small = new RemoteViews(getPackageName(), R.layout.note_small);
        RemoteViews large = new RemoteViews(getPackageName(), R.layout.note_large);
        for (RemoteViews v : new RemoteViews[]{small, large}) {
            v.setTextViewText(R.id.name, title);
            float size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v == small ? 26 : 54,
                    getResources().getDisplayMetrics());
            clock(v, R.id.clock, R.id.clock_paused, left, true, "%s", size, "sans-serif-medium");
            v.setOnClickPendingIntent(R.id.pause, action(PAUSE));
        }
        small.setImageViewResource(R.id.pause, paused ? R.drawable.ic_play : R.drawable.ic_pause);
        small.setContentDescription(R.id.pause, paused ? "Resume" : "Pause");

        large.setViewVisibility(R.id.pause, paused ? View.GONE : View.VISIBLE);
        large.setViewVisibility(R.id.paused_buttons, paused ? View.VISIBLE : View.GONE);
        large.setOnClickPendingIntent(R.id.resume, action(PAUSE));
        large.setOnClickPendingIntent(R.id.stop, action(STOP));
        boolean last = p.totalLeftMs == p.stepLeftMs;
        String next = ready ? "First: " + Plan.clock(p.stepLeftMs) + " " + plan.name(0)
                : paused ? name
                : last ? "Last interval"
                : plan.steps.size() == 1 ? ""
                : "Next: " + Plan.clock(plan.nextMs(p)) + " " + plan.name((p.step + 1) % plan.steps.size());
        large.setTextViewText(R.id.next, next);
        large.setViewVisibility(R.id.next, next.isEmpty() ? View.GONE : View.VISIBLE);
        large.setViewVisibility(R.id.total_row, ready ? View.GONE : View.VISIBLE);
        large.setTextViewText(R.id.round, "Round " + (p.round + 1) + "  ·  ");
        boolean limited = p.totalLeftMs >= 0;
        clock(large, R.id.total, R.id.total_paused, limited ? p.totalLeftMs : Math.max(0, now), limited,
                limited ? "%s left" : "%s so far",
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15, getResources().getDisplayMetrics()),
                "sans-serif");
        return b.setContentTitle(title).setCustomContentView(small).setCustomBigContentView(large)
                .setOngoing(true).setColorized(true)
                .setColor(ready ? MainActivity.READY : MainActivity.COLORS[Plan.look(p.step, plan.steps.size())])
                .build();
    }

    /** Android ticks the running clock itself; a paused one has to be plain text to stand still. */
    private void clock(RemoteViews v, int live, int still, long ms, boolean down, String format, float size, String font) {
        // Android rounds down. The app rounds a countdown up, hence the extra 999 ms.
        long now = SystemClock.elapsedRealtime(), shown = down ? ms + 999 : ms;
        v.setChronometerCountDown(live, down);
        v.setChronometer(live, down ? now + shown : now - shown, format, !paused);
        // Android writes 04:59 where the app has 4:59, so push the extra zero out of view.
        int zero = 0;
        if (shown < TEN_MINUTES) {
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setTextSize(size);
            paint.setTypeface(Typeface.create(font, Typeface.NORMAL));
            paint.setFontFeatureSettings("tnum");
            zero = Math.round(paint.measureText("0"));
        }
        v.setViewPadding(live, -zero, 0, 0, 0);
        v.setTextViewText(still, String.format(format, Plan.clock(ms / 1000 * 1000 + (down && ms % 1000 > 0 ? 1000 : 0))));
        v.setViewVisibility(live, paused ? View.GONE : View.VISIBLE);
        v.setViewVisibility(still, paused ? View.VISIBLE : View.GONE);
    }

    /** Changes when a clock in the notification passes ten minutes and so gains or loses a digit. */
    private static int widths(Plan.Position p, long now) {
        long total = p.totalLeftMs < 0 ? now : p.totalLeftMs + 999;
        return (p.stepLeftMs + 999 < TEN_MINUTES ? 1 : 0) + (total < TEN_MINUTES ? 2 : 0);
    }
    private PendingIntent action(String action) {
        return PendingIntent.getService(this, 0,
                new Intent(this, TimerService.class).setAction(action), PendingIntent.FLAG_IMMUTABLE);
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
