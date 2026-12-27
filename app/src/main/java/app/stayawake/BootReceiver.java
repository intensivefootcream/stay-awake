package app.stayawake;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After a reboot or app update: make sure the user's screen timeout is back to normal. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            // Just updated: forget an "update available" that is now installed.
            String avail = State.availableVersion(context);
            if (avail != null && !Updates.isNewer(avail, UpdateManager.currentVersion(context))) {
                State.setAvailableVersion(context, null);
            }
            UpdateManager.clearNotification(context);
            new java.io.File(context.getCacheDir(), "update.apk").delete();
        }
        UpdateManager.schedule(context);
        if (AwakeService.instance != null) return;
        TimeoutOverride.restore(context);
        State.setOn(context, false, 0);
        State.refreshTile(context);
    }
}
