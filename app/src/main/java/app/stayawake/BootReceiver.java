package app.stayawake;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After a reboot or app update: make sure the user's screen timeout is back to normal. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (AwakeService.instance != null) return;
        TimeoutOverride.restore(context);
        State.setOn(context, false, 0);
        State.refreshTile(context);
    }
}
