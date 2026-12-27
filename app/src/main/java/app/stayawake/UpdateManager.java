package app.stayawake;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Schedules the daily check and tells the user when a new version is out. */
final class UpdateManager {
    static final String ACTION_UPDATE = "app.stayawake.UPDATE";
    private static final String TAG = "StayAwake";
    private static final int JOB_ID = 4242;
    private static final String CHANNEL = "updates";
    private static final int NOTIF_ID = 2;

    /** One background thread for checks and downloads. */
    static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private UpdateManager() {}

    static String currentVersion(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "0";
        }
    }

    static long currentVersionCode(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    /**
     * Turn the daily check on or off to match the setting. Safe to call often, and it
     * never crashes the app: a problem here only means no automatic check.
     */
    static void schedule(Context c) {
        try {
            scheduleOrThrow(c);
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not schedule the update check", e);
        }
    }

    private static void scheduleOrThrow(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null) return;
        if (!State.autoUpdate(c)) {
            js.cancel(JOB_ID);
            return;
        }
        if (js.getPendingJob(JOB_ID) != null) return;
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, UpdateJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.HOURS.toMillis(24))
                .setPersisted(true)
                .build();
        js.schedule(job);
    }

    /** Blocking. Returns the newer release, or null when up to date. Throws on network errors. */
    static Updates.Release check(Context c) throws Exception {
        String current = currentVersion(c);
        Updates.Release r = Updates.fetchLatest("StayAwake/" + current + " (Android)");
        State.setLastUpdateCheck(c, System.currentTimeMillis());
        if (r != null && Updates.isNewer(r.version, current)) {
            State.setAvailableVersion(c, r.version);
            return r;
        }
        State.setAvailableVersion(c, null);
        return null;
    }

    /** Notify once per new version. Tapping opens the app, which downloads and installs. */
    static void notifyAvailable(Context c, Updates.Release r) {
        if (r.version.equals(State.notifiedVersion(c))) return;
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,
                c.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 3,
                new Intent(c, MainActivity.class).setAction(ACTION_UPDATE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle(c.getString(R.string.update_notif_title, r.version))
                .setContentText(c.getString(R.string.update_notif_text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(NOTIF_ID, n);
            State.setNotifiedVersion(c, r.version);
        } catch (SecurityException e) {
            Log.w(TAG, "Could not post update notification", e);
        }
    }

    static void clearNotification(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTIF_ID);
    }
}
