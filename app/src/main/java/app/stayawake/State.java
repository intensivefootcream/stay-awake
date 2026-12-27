package app.stayawake;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.service.quicksettings.TileService;

/** Small wrapper around SharedPreferences holding everything the app remembers. */
final class State {
    private static final String FILE = "stay_awake";
    private static final String K_ACTIVE = "active";
    private static final String K_END_AT = "end_at";            // 0 = no end time
    private static final String K_MINUTES = "default_minutes";  // 0 = until turned off
    private static final String K_USE_TIMEOUT = "use_timeout_override";
    private static final String K_ORIG_TIMEOUT = "original_timeout"; // -1 = nothing saved
    private static final String K_AUTO_UPDATE = "auto_update";
    private static final String K_LAST_CHECK = "last_update_check";
    private static final String K_AVAILABLE = "available_version";
    private static final String K_NOTIFIED = "notified_version";

    static final int[] DURATIONS = {0, 15, 30, 60, 120};

    private State() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static boolean isOn(Context c) {
        SharedPreferences p = p(c);
        if (!p.getBoolean(K_ACTIVE, false)) return false;
        long end = p.getLong(K_END_AT, 0);
        return end == 0 || end > System.currentTimeMillis();
    }

    static long endAt(Context c) { return p(c).getLong(K_END_AT, 0); }

    static void setOn(Context c, boolean on, long endAt) {
        p(c).edit().putBoolean(K_ACTIVE, on).putLong(K_END_AT, on ? endAt : 0).apply();
    }

    static int defaultMinutes(Context c) { return p(c).getInt(K_MINUTES, 0); }

    static void setDefaultMinutes(Context c, int m) { p(c).edit().putInt(K_MINUTES, m).apply(); }

    static boolean useTimeoutOverride(Context c) { return p(c).getBoolean(K_USE_TIMEOUT, true); }

    static void setUseTimeoutOverride(Context c, boolean v) {
        p(c).edit().putBoolean(K_USE_TIMEOUT, v).apply();
    }

    static int originalTimeout(Context c) { return p(c).getInt(K_ORIG_TIMEOUT, -1); }

    static void setOriginalTimeout(Context c, int ms) {
        p(c).edit().putInt(K_ORIG_TIMEOUT, ms).commit();
    }

    // ---- Updates ----

    static boolean autoUpdate(Context c) { return p(c).getBoolean(K_AUTO_UPDATE, true); }

    static void setAutoUpdate(Context c, boolean v) { p(c).edit().putBoolean(K_AUTO_UPDATE, v).apply(); }

    static long lastUpdateCheck(Context c) { return p(c).getLong(K_LAST_CHECK, 0); }

    static void setLastUpdateCheck(Context c, long t) { p(c).edit().putLong(K_LAST_CHECK, t).apply(); }

    /** Newer version seen on GitHub, or null. */
    static String availableVersion(Context c) { return p(c).getString(K_AVAILABLE, null); }

    static void setAvailableVersion(Context c, String v) { p(c).edit().putString(K_AVAILABLE, v).apply(); }

    static String notifiedVersion(Context c) { return p(c).getString(K_NOTIFIED, null); }

    static void setNotifiedVersion(Context c, String v) { p(c).edit().putString(K_NOTIFIED, v).apply(); }

    /** Ask the Quick Settings tile to redraw itself. */
    static void refreshTile(Context c) {
        try {
            TileService.requestListeningState(c, new ComponentName(c, AwakeTileService.class));
        } catch (Exception ignored) {
        }
    }

    static String durationLabel(int minutes) {
        if (minutes == 0) return "∞";
        if (minutes < 60) return minutes + " min";
        return (minutes / 60) + " h";
    }

    static String remainingText(Context c) {
        long end = endAt(c);
        if (end == 0) return "Until turned off";
        long mins = Math.max(0, (end - System.currentTimeMillis() + 59_999) / 60_000);
        if (mins >= 60) return (mins / 60) + " h " + (mins % 60) + " min left";
        return mins + " min left";
    }
}
