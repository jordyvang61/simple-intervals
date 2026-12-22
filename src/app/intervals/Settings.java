package app.intervals;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The one saved setup. Remembered between launches. */
final class Settings {
    final Plan plan = new Plan();
    int savedLimit = 15 * 60;    // kept while "stop after" is off
    boolean leadIn, beeps, vibrate;
    int sound;                   // which of Synth.SETS

    static Settings load(Context c) {
        Settings s = new Settings();
        SharedPreferences p = prefs(c);
        try {
            JSONArray a = new JSONArray(p.getString("steps", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                String name = o.getString("name");
                // Before 1.2 the automatic names were saved as if typed in.
                if (!p.contains("autoNames") && (name.matches("Interval \\d+")
                        || i == 0 && name.equals("Work") || i == 1 && name.equals("Rest"))) name = "";
                s.plan.steps.add(new Plan.Step(name, Math.max(1, o.getInt("seconds"))));
            }
        } catch (JSONException e) {
            s.plan.steps.clear();
        }
        if (s.plan.steps.isEmpty()) {
            s.plan.steps.add(new Plan.Step("", 60));     // with the 15 minute limit, exactly 10 rounds
            s.plan.steps.add(new Plan.Step("", 30));
        }
        s.savedLimit = p.getInt("limit", s.savedLimit);
        s.plan.limitSeconds = p.getBoolean("limitOn", true) ? s.savedLimit : 0;
        s.leadIn = p.getBoolean("leadIn", true);
        s.beeps = p.getBoolean("beeps", true);
        s.vibrate = p.getBoolean("vibrate", false);
        s.sound = Math.max(0, Math.min(Synth.SETS.length - 1, p.getInt("sound", 0)));
        if (!p.contains("autoNames")) s.save(c);
        return s;
    }

    /** Forgets the saved setup and returns the defaults. */
    static Settings reset(Context c) {
        prefs(c).edit().clear().apply();
        return load(c);
    }

    void save(Context c) {
        JSONArray a = new JSONArray();
        try {
            for (Plan.Step st : plan.steps) {
                a.put(new JSONObject().put("name", st.name).put("seconds", st.seconds));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs(c).edit().putString("steps", a.toString()).putInt("limit", savedLimit)
                .putBoolean("limitOn", plan.limitSeconds > 0).putBoolean("leadIn", leadIn)
                .putBoolean("beeps", beeps).putBoolean("vibrate", vibrate).putInt("sound", sound)
                .putBoolean("autoNames", true).apply();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("setup", Context.MODE_PRIVATE);
    }
}
