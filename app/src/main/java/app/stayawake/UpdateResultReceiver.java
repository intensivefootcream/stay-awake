package app.stayawake;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;

/** Receives the installer's answer; shows Android's "Update?" confirmation when asked. */
public class UpdateResultReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = Build.VERSION.SDK_INT >= 33
                    ? intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class)
                    : intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirm);
                    return;
                } catch (RuntimeException ignored) {
                }
            }
            Toast.makeText(context, R.string.update_failed, Toast.LENGTH_LONG).show();
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            // Includes the user tapping Cancel: nothing changes, 1.x stays installed.
            int msg = status == PackageInstaller.STATUS_FAILURE_ABORTED
                    ? R.string.update_cancelled : R.string.update_failed;
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show();
        }
        // On success Android restarts the app as the new version.
    }
}
