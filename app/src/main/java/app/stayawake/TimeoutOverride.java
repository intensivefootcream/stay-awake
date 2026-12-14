package app.stayawake;

import android.content.Context;
import android.provider.Settings;
import android.util.Log;

/**
 * Raises the system "Screen timeout" while Stay Awake is on and puts the user's own
 * value back afterwards. The original value is saved before it is changed, so it is
 * restored even after a crash or a reboot (see BootReceiver).
 */
final class TimeoutOverride {
    private static final String TAG = "StayAwake";
    private static final int MAX = Integer.MAX_VALUE;

    private TimeoutOverride() {}

    static void apply(Context c) {
        if (!Settings.System.canWrite(c)) return;
        try {
            int current = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT);
            if (State.originalTimeout(c) < 0 && current != MAX) {
                State.setOriginalTimeout(c, current);
            }
            Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, MAX);
        } catch (Exception e) {
            Log.w(TAG, "Could not raise screen timeout", e);
        }
    }

    static void restore(Context c) {
        int original = State.originalTimeout(c);
        if (original < 0) return;
        if (!Settings.System.canWrite(c)) return; // keep it saved; try again later
        try {
            Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, original);
            State.setOriginalTimeout(c, -1);
        } catch (Exception e) {
            Log.w(TAG, "Could not restore screen timeout", e);
        }
    }
}
