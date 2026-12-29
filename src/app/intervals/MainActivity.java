package app.intervals;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

/** Three screens: the setup, the settings behind its gear, and the running timer. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF111315, CARD = 0xFF1E2124, TEXT = 0xFFF3F3EF, MUTED = 0xFFA3A9AE;
    static final int INK = 0xFF0B0D0E, READY = 0xFFE4E4DD;
    static final int[] COLORS = {0xFF5BD66F, 0xFF6FB7FF, 0xFFFFC24D, 0xFFC9A2FF};
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;
    private Settings settings;
    private FrameLayout root;
    private View setup, options, running;
    private boolean showingOptions;
    private Button[] soundButtons;
    private Sounds sample;
    private LinearLayout stepList;
    private TextView limitLabel, limitTime, summary;
    private TextView runName, runClock, runNext, runTotal, runSilent, setupSilent;
    private Button mainButton, stopButton;
    private Boolean showingRun;
    private AlertDialog dialog;
    private int buttonState = -1;
    private long buttonsChangedAt;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        settings = Settings.load(this);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets b = in.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(b.left, b.top, b.right, b.bottom);
            } else {
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            }
            return in;
        });
        root.addView(setup = buildSetup());
        root.addView(options = buildOptions());
        options.setVisibility(View.GONE);
        Sounds.prepare(settings.sound);      // so Start never waits for them
        root.addView(running = buildRunning());
        setContentView(root);
        showSteps();
    }

    @Override protected void onResume() {
        super.onResume();
        if (TimerService.current == null) {
            if (TimerService.canResume(this)) TimerService.resume(this);
            else TimerService.clearNotification(this);    // an old "Finished"
        }
        refresh();
    }
    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresh);
        stopSample();
    }

    @Override public void onBackPressed() {
        TimerService t = TimerService.current;
        if (t != null && t.finished) { t.end(); refresh(); }
        else if (t != null) moveTaskToBack(true);     // keep running
        else if (showingOptions) showOptions(false);
        else super.onBackPressed();
    }

    /** Without this, a Menu key opens an empty, invisible menu that swallows every other key. */
    @Override public boolean onCreateOptionsMenu(Menu menu) { return false; }

    // ---- Setup screen ----

    private View buildSetup() {
        LinearLayout list = column();
        list.setPadding(dp(16), dp(20), dp(16), dp(16));
        TextView title = text(getString(R.string.app_name), 30, TEXT, true);
        title.setPadding(dp(4), 0, 0, 0);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
        ImageButton gear = iconButton(R.drawable.ic_settings, "Settings", MUTED);
        gear.setOnClickListener(v -> showOptions(true));
        head.addView(gear, new LinearLayout.LayoutParams(dp(48), dp(48)));
        list.addView(head, margins(MATCH, WRAP, 0, 0, 0, dp(12)));

        stepList = column();
        list.addView(stepList);
        Button add = button("+ Add interval", CARD, TEXT);
        add.setOnClickListener(v -> editStep(-1));
        list.addView(add, margins(MATCH, dp(52), 0, 0, 0, dp(24)));

        LinearLayout limit = card();
        limitLabel = text("", 17, TEXT, false);
        limitTime = text("", 24, TEXT, true);
        limitTime.setPadding(dp(12), dp(8), dp(16), dp(8));
        Switch on = new Switch(this);
        on.setChecked(settings.plan.limitSeconds > 0);
        on.setContentDescription("Stop automatically");
        on.setOnCheckedChangeListener((b, checked) -> {
            settings.plan.limitSeconds = checked ? settings.savedLimit : 0;
            changed();
        });
        limit.addView(limitLabel, new LinearLayout.LayoutParams(0, WRAP, 1));
        limit.addView(limitTime);
        limit.addView(on);
        limit.setOnClickListener(v -> {
            if (settings.plan.limitSeconds == 0) on.setChecked(true);
            else pickTime("Stop after", null, null, settings.savedLimit, (n, s) -> {
                settings.savedLimit = settings.plan.limitSeconds = s;
                changed();
            }, null);
        });
        list.addView(limit, margins(MATCH, WRAP, 0, 0, 0, dp(24)));


        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        scroll.setDefaultFocusHighlightEnabled(false);     // a keyboard would turn the whole list grey
        LinearLayout page = column();
        page.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        setupSilent = silentWarning(COLORS[2]);
        page.addView(setupSilent);
        summary = text("", 16, MUTED, false);
        summary.setGravity(Gravity.CENTER);
        page.addView(summary, margins(MATCH, WRAP, dp(16), dp(8), dp(16), dp(8)));
        Button start = button("Start", COLORS[0], INK);
        start.setTextSize(24);
        start.setOnClickListener(v -> { if (settled()) start(); });
        page.addView(start, margins(MATCH, dp(72), dp(16), 0, dp(16), dp(16)));
        return page;
    }

    private void changed() {
        settings.save(this);
        showSteps();
    }

    // ---- Settings screen: what you set once ----

    private View buildOptions() {
        LinearLayout list = column();
        list.setPadding(dp(16), dp(20), dp(16), dp(16));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton back = iconButton(R.drawable.ic_back, "Back", TEXT);
        back.setOnClickListener(v -> showOptions(false));
        LinearLayout.LayoutParams edge = new LinearLayout.LayoutParams(dp(48), dp(48));
        edge.leftMargin = -dp(8);            // lines the arrow up with the cards
        head.addView(back, edge);
        TextView title = text("Settings", 30, TEXT, true);
        title.setPadding(dp(4), 0, 0, 0);
        head.addView(title);
        list.addView(head, margins(MATCH, WRAP, 0, 0, 0, dp(12)));

        list.addView(text("Sound", 15, MUTED, false), margins(WRAP, WRAP, dp(4), 0, 0, dp(8)));
        soundButtons = new Button[Synth.SETS.length];
        for (int i = 0; i < soundButtons.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            for (int k = i; k < i + 2; k++) {
                final int set = k;
                Button b = soundButtons[k] = button(Synth.SETS[k], CARD, TEXT);
                b.setTextSize(20);
                b.setOnClickListener(v -> pickSound(set));
                LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(68), 1);
                if (k > i) half.leftMargin = dp(8);
                row.addView(b, half);
            }
            list.addView(row, margins(MATCH, WRAP, 0, 0, 0, dp(8)));
        }
        markSound();

        View first = toggle("5 second countdown to start", settings.leadIn, (b, c) -> { settings.leadIn = c; changed(); });
        list.addView(first, margins(MATCH, WRAP, 0, dp(12), 0, 0));
        list.addView(toggle("3-2-1 beeps before each chime", settings.beeps, (b, c) -> { settings.beeps = c; changed(); }));
        list.addView(toggle("Vibrate", settings.vibrate, (b, c) -> { settings.vibrate = c; changed(); }));
        Button reset = button("Reset to defaults", 0, MUTED);
        reset.setOnClickListener(v -> confirmReset());
        list.addView(reset, margins(MATCH, dp(52), 0, dp(20), 0, 0));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        scroll.setDefaultFocusHighlightEnabled(false);
        return scroll;
    }

    private void showOptions(boolean show) {
        showingOptions = show;
        if (!show) stopSample();
        if (showingRun != null && showingRun) return;
        setup.setVisibility(show ? View.GONE : View.VISIBLE);
        options.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void markSound() {
        for (int i = 0; i < soundButtons.length; i++) {
            boolean on = i == settings.sound;
            soundButtons[i].setBackground(pressable(on ? COLORS[0] : CARD, 0x33FFFFFF));
            soundButtons[i].setTextColor(on ? INK : TEXT);
            soundButtons[i].setSelected(on);          // read out by TalkBack
        }
    }

    /** Chooses a set and plays its first chime. Made in the background, as a new set takes a moment. */
    private void pickSound(int set) {
        settings.sound = set;
        changed();
        markSound();
        if (sample != null && sample.set == set) {
            sample.chime(0);
            return;
        }
        new Thread(() -> {
            Sounds made = new Sounds(this, handler, set);
            handler.post(() -> {
                if (!showingOptions || settings.sound != set || isDestroyed()) {   // moved on already
                    made.release();
                    return;
                }
                stopSample();
                sample = made;
                sample.chime(0);
            });
        }).start();
    }

    private void stopSample() {
        if (sample != null) sample.release();
        sample = null;
    }

    private void confirmReset() {
        if (dialog != null && dialog.isShowing()) return;
        dialog = new AlertDialog.Builder(this).setTitle("Reset to defaults?")
                .setMessage("This replaces your intervals, stop time and other settings. It can't be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (d, w) -> {
                    settings = Settings.reset(this);
                    root.removeView(setup);           // rebuilt, so the switches follow
                    root.removeView(options);
                    root.addView(setup = buildSetup(), 0);
                    root.addView(options = buildOptions(), 1);
                    showSteps();
                    showOptions(true);
                    Sounds.prepare(settings.sound);
                }).show();
    }

    private void showSteps() {
        Plan plan = settings.plan;
        stepList.removeAllViews();
        for (int i = 0; i < plan.steps.size(); i++) {
            final int index = i;
            Plan.Step s = plan.steps.get(i);
            LinearLayout row = card();
            View bar = new View(this);
            bar.setBackground(shape(COLORS[Plan.look(i, plan.steps.size())], 6));
            row.addView(bar, margins(dp(12), dp(36), 0, 0, dp(16), 0));
            TextView name = text(plan.name(i), 20, TEXT, false);
            name.setSingleLine();
            name.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams fill = new LinearLayout.LayoutParams(0, WRAP, 1);
            fill.rightMargin = dp(12);
            row.addView(name, fill);
            row.addView(text(Plan.clock(s.seconds * 1000L), 28, TEXT, true));
            row.setOnClickListener(v -> editStep(index));
            stepList.addView(row, margins(MATCH, WRAP, 0, 0, 0, dp(8)));
        }
        boolean limited = plan.limitSeconds > 0;
        limitLabel.setText(limited ? "Stop after" : "Stop automatically");
        limitTime.setText(Plan.clock(settings.savedLimit * 1000L));
        limitTime.setVisibility(limited ? View.VISIBLE : View.GONE);
        if (!limited) {
            summary.setText("Repeats until you stop it");
        } else {
            int full = plan.limitSeconds / plan.cycleSeconds(), rest = plan.limitSeconds % plan.cycleSeconds();
            summary.setText(full == 0 ? "Stops before one full round (" + Plan.clock(plan.cycleSeconds() * 1000L) + ")"
                    : full + (full == 1 ? " round" : " rounds")
                    + (rest == 0 ? "" : ", then " + Plan.clock(rest * 1000L) + " of the next"));
        }
    }

    private interface OnTime { void set(String name, int seconds); }

    private void editStep(int index) {
        boolean isNew = index < 0;
        List<Plan.Step> steps = settings.plan.steps;
        Plan.Step old = isNew ? new Plan.Step("", 60) : steps.get(index);
        String auto = Plan.autoName(isNew ? steps.size() : index);
        pickTime(isNew ? "Add interval" : "Edit interval", old.name, auto, old.seconds, (name, seconds) -> {
            Plan.Step s = new Plan.Step(name.equals(auto) ? "" : name, seconds);
            if (isNew) steps.add(s); else steps.set(index, s);
            changed();
        }, isNew || steps.size() == 1 ? null : () -> { steps.remove(index); changed(); });
    }

    /** A null name means there is no name to edit; a null remove hides that button. An empty name shows auto. */
    private void pickTime(String title, String name, String auto, int seconds, OnTime done, Runnable remove) {
        if (dialog != null && dialog.isShowing()) return;
        LinearLayout box = column();
        box.setPadding(dp(24), dp(8), dp(24), 0);
        EditText field = new EditText(this);
        if (name != null) {
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
            field.setText(name);
            field.setHint(auto);
            field.setSelectAllOnFocus(true);
            field.setId(View.generateViewId());
            TextView label = text("Name", 14, MUTED, false);
            label.setPadding(dp(4), dp(8), 0, 0);
            label.setLabelFor(field.getId());
            box.addView(label);
            box.addView(field);
        }
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setFocusableInTouchMode(true);     // so the keyboard only opens when the name is tapped
        NumberPicker min = picker(name != null ? 99 : 600, seconds / 60, false);
        NumberPicker sec = picker(59, seconds % 60, true);
        min.setContentDescription("Minutes");
        sec.setContentDescription("Seconds");
        row.addView(min);
        TextView minLabel = text(" min  ", 17, MUTED, false), secLabel = text(" sec", 17, MUTED, false);
        minLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);     // the pickers leave no room to grow
        secLabel.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        row.addView(minLabel);
        row.addView(sec);
        row.addView(secLabel);
        box.addView(row);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(title).setView(scroll)
                .setNegativeButton("Cancel", null).setPositiveButton("Save", null);
        if (remove != null) b.setNeutralButton("Remove", (d, w) -> remove.run());
        dialog = b.show();
        row.requestFocus();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            min.clearFocus();                  // commits a typed number
            sec.clearFocus();
            int total = min.getValue() * 60 + sec.getValue();
            if (total == 0) {
                Toast.makeText(this, "Set at least 1 second", Toast.LENGTH_SHORT).show();
                return;
            }
            done.set(field.getText().toString().trim(), total);
            dialog.dismiss();
        });
    }

    private NumberPicker picker(int max, int value, boolean seconds) {
        NumberPicker p = new NumberPicker(this);
        p.setMinValue(0);
        p.setMaxValue(max);
        p.setValue(value);
        p.setWrapSelectorWheel(seconds);
        return p;
    }

    private void start() {
        // Only for the controls in the notification shade. The timer works without it, so ask once.
        if (Build.VERSION.SDK_INT >= 33 && !getPreferences(MODE_PRIVATE).getBoolean("asked", false)
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("asked", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            return;
        }
        TimerService.start(this);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { TimerService.start(this); }

    // ---- Running screen ----

    private View buildRunning() {
        // Leave space for the clock even in landscape, split screen and large text.
        LinearLayout page = new LinearLayout(this) {
            private int lastHeight = -1;
            @Override protected void onMeasure(int width, int height) {
                int available = MeasureSpec.getSize(height);
                if (lastHeight != available) {
                    lastHeight = available;
                    boolean shortScreen = available < dp(450);
                    int side = dp(shortScreen ? 16 : 20);
                    setPadding(side, dp(shortScreen ? 4 : 24), side, dp(shortScreen ? 8 : 16));
                    runName.getLayoutParams().height = shortScreen ? dp(36) : sp(56);
                    runName.setMaxLines(shortScreen ? 1 : 2);
                    runName.setEllipsize(TextUtils.TruncateAt.END);
                    runNext.getLayoutParams().height = shortScreen ? dp(26) : sp(34);
                    LayoutParams total = (LayoutParams)runTotal.getLayoutParams();
                    total.height = shortScreen ? dp(22) : sp(26);
                    total.topMargin = dp(shortScreen ? 0 : 8);
                    total.bottomMargin = dp(shortScreen ? 4 : 20);
                    LayoutParams warning = (LayoutParams)runSilent.getLayoutParams();
                    warning.height = shortScreen ? dp(24) : dp(44);
                    warning.bottomMargin = dp(shortScreen ? 2 : 12);
                    int actionHeight = dp(shortScreen ? 54 : 80);
                    stopButton.getLayoutParams().height = actionHeight;
                    mainButton.getLayoutParams().height = actionHeight;
                }
                super.onMeasure(width, height);
            }
        };
        page.setOrientation(LinearLayout.VERTICAL);
        runName = text("", 40, INK, true);
        runClock = text("", 100, INK, true);
        runNext = text("", 22, INK, false);
        runTotal = text("", 18, INK, false);
        for (TextView t : new TextView[]{runName, runClock, runNext, runTotal}) {
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(1);
        }
        runName.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        runName.setMaxLines(2);              // long names shrink and wrap instead of being cut off
        runName.setAutoSizeTextTypeUniformWithConfiguration(12, 40, 2, TypedValue.COMPLEX_UNIT_SP);
        runTotal.setAutoSizeTextTypeUniformWithConfiguration(10, 18, 1, TypedValue.COMPLEX_UNIT_SP);
        runNext.setEllipsize(TextUtils.TruncateAt.END);
        runNext.setAutoSizeTextTypeUniformWithConfiguration(10, 22, 1, TypedValue.COMPLEX_UNIT_SP);
        runClock.setAutoSizeTextTypeUniformWithConfiguration(18, 260, 2, TypedValue.COMPLEX_UNIT_SP);
        page.addView(runName, new LinearLayout.LayoutParams(MATCH, sp(56)));
        page.addView(runClock, new LinearLayout.LayoutParams(MATCH, 0, 1));
        page.addView(runNext, new LinearLayout.LayoutParams(MATCH, WRAP));
        page.addView(runTotal, margins(MATCH, sp(26), 0, dp(8), 0, dp(20)));
        runSilent = silentWarning(INK);
        runSilent.setMaxLines(2);
        runSilent.setAutoSizeTextTypeUniformWithConfiguration(9, 16, 1, TypedValue.COMPLEX_UNIT_SP);
        page.addView(runSilent, margins(MATCH, WRAP, 0, 0, 0, dp(12)));
        LinearLayout buttons = new LinearLayout(this);
        stopButton = button("Stop", 0x26000000, INK);
        stopButton.setTextSize(22);
        stopButton.setOnClickListener(v -> {
            if (!settled()) return;
            if (TimerService.current != null) TimerService.current.end();
            refresh();
        });
        mainButton = button("Pause", INK, TEXT);
        mainButton.setTextSize(22);
        mainButton.setOnClickListener(v -> {
            if (!settled()) return;
            TimerService t = TimerService.current;
            if (t != null) { if (t.finished) t.end(); else t.togglePause(); }
            refresh();
        });
        for (Button b : new Button[]{stopButton, mainButton}) {
            b.setMaxLines(1);
            b.setAutoSizeTextTypeUniformWithConfiguration(10, 22, 1, TypedValue.COMPLEX_UNIT_SP);
        }
        LinearLayout.LayoutParams left = new LinearLayout.LayoutParams(0, dp(80), 1);
        left.rightMargin = dp(12);
        buttons.addView(stopButton, left);
        buttons.addView(mainButton, new LinearLayout.LayoutParams(0, dp(80), 1));
        page.addView(buttons);
        return page;
    }

    /** False just after the big buttons change, so a double tap cannot hit whatever replaced the first one. */
    private boolean settled() { return SystemClock.uptimeMillis() - buttonsChangedAt > 600; }

    private void refresh() {
        handler.removeCallbacks(refresh);
        TimerService t = TimerService.current;
        int state = t == null ? 0 : t.finished ? 1 : t.paused ? 2 : 3;
        if (state != buttonState) {
            if (buttonState >= 0) buttonsChangedAt = SystemClock.uptimeMillis();
            buttonState = state;
        }
        showRun(t != null);
        int silent = getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_MUSIC) == 0
                ? View.VISIBLE : View.GONE;
        runSilent.setVisibility(silent);
        setupSilent.setVisibility(silent);
        if (t != null) {
            keepOn(!t.paused && !t.finished);
            stopButton.setVisibility(t.paused ? View.VISIBLE : View.GONE);   // two taps to stop, so no accidents
            set(mainButton, t.finished ? "Done" : t.paused ? "Resume" : "Pause");
            long now = t.elapsed();
            Plan.Position p = t.plan.at(Math.max(0, now));
            if (t.finished || p.done) {
                root.setBackgroundColor(READY);
                set(runName, "Finished");
                set(runClock, Plan.clock(t.plan.limitSeconds * 1000L));
                set(runNext, "");
                set(runTotal, "");
            } else if (now < 0) {
                root.setBackgroundColor(READY);
                set(runName, t.paused ? "Paused" : "Get ready");
                set(runClock, String.valueOf((-now + 999) / 1000));
                set(runNext, "First: " + Plan.clock(t.plan.at(0).stepLeftMs) + " " + t.plan.name(0));
                set(runTotal, "");
            } else {
                root.setBackgroundColor(COLORS[Plan.look(p.step, t.plan.steps.size())]);
                set(runName, t.paused ? "Paused" : t.plan.name(p.step));
                set(runClock, Plan.clock(p.stepLeftMs));
                boolean last = p.totalLeftMs == p.stepLeftMs;
                int count = t.plan.steps.size();
                set(runNext, t.paused ? t.plan.name(p.step) : last ? "Last interval" : count == 1 ? ""
                        : "Next: " + Plan.clock(t.plan.nextMs(p)) + " " + t.plan.name((p.step + 1) % count));
                set(runTotal, "Round " + (p.round + 1) + "  ·  " + (p.totalLeftMs < 0
                        ? Plan.clock(now / 1000 * 1000) + " so far" : Plan.clock(p.totalLeftMs) + " left"));
            }
        }
        handler.postDelayed(refresh, state == 3 ? 50 : 200);
    }

    private void showRun(boolean run) {
        if (showingRun != null && showingRun == run) return;
        showingRun = run;
        if (run) showingOptions = false;
        setup.setVisibility(run || showingOptions ? View.GONE : View.VISIBLE);
        options.setVisibility(!run && showingOptions ? View.VISIBLE : View.GONE);
        running.setVisibility(run ? View.VISIBLE : View.GONE);
        if (!run) { root.setBackgroundColor(BG); keepOn(false); }
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(run);
        if (Build.VERSION.SDK_INT >= 30) {     // dark status icons on the bright running screen
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(run ? light : 0, light);
        }
    }

    private TextView silentWarning(int color) {
        TextView t = text("Media volume is off. Chimes are muted.", 16, color, true);
        t.setGravity(Gravity.CENTER);
        t.setVisibility(View.GONE);
        return t;
    }

    private void keepOn(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    // ---- View helpers ----

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private int sp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics()));
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight(dp(68));
        l.setPadding(dp(16), dp(8), dp(16), dp(8));
        l.setBackground(pressable(CARD, 0x33FFFFFF));
        return l;
    }

    private View toggle(String label, boolean on, CompoundButton.OnCheckedChangeListener change) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextSize(17);
        s.setTextColor(TEXT);
        s.setChecked(on);
        s.setMinHeight(dp(52));
        s.setPadding(dp(16), dp(6), dp(16), dp(6));
        s.setOnCheckedChangeListener(change);
        return s;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private Button button(String s, int fill, int color) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(color);
        b.setStateListAnimator(null);
        b.setBackground(pressable(fill, color & 0x33FFFFFF));
        return b;
    }

    private ImageButton iconButton(int icon, String label, int color) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(icon);
        b.setImageTintList(ColorStateList.valueOf(color));
        b.setContentDescription(label);
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, shape(0xFFFFFFFF, 24)));
        return b;
    }

    private RippleDrawable pressable(int fill, int ripple) {
        return new RippleDrawable(ColorStateList.valueOf(ripple), shape(fill, 16), shape(0xFFFFFFFF, 16));
    }

    private GradientDrawable shape(int fill, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private static LinearLayout.LayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }
}
