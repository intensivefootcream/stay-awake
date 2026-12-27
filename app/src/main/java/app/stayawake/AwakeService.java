package app.stayawake;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the screen on using three independent methods at the same time, so that if
 * Samsung DeX ignores one of them the others still work:
 *
 *  1. A screen wake lock (the classic "caffeine" method).
 *  2. A 1×1 invisible overlay window with FLAG_KEEP_SCREEN_ON on every display
 *     (needs "Display over other apps"). This is the method DeX respects best,
 *     because it is a real window, just like a video player keeping the screen on.
 *  3. Temporarily raising the system screen-timeout to the maximum, and putting the
 *     original value back when switched off (needs "Modify system settings").
 */
public class AwakeService extends Service {
    static final String ACTION_START = "app.stayawake.START";
    static final String ACTION_STOP = "app.stayawake.STOP";
    static final String EXTRA_MINUTES = "minutes";

    private static final String TAG = "StayAwake";
    private static final String CHANNEL = "awake";
    private static final int NOTIF_ID = 1;

    /** Lets the tile and the app reach the running service directly. */
    static volatile AwakeService instance;

    /** True only while the screen is actually being kept on (set after startForeground succeeded). */
    private volatile boolean active;

    /** The real service state, as opposed to the saved preference. */
    static boolean isActive() {
        AwakeService s = instance;
        return s != null && s.active;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoOff = this::stopAwake;
    private final List<WindowManager> overlayWms = new ArrayList<>();
    private final List<View> overlayViews = new ArrayList<>();
    private PowerManager.WakeLock wakeLock;
    private DisplayManager displayManager;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { addOverlays(); }
        @Override public void onDisplayRemoved(int id) { addOverlays(); }
        @Override public void onDisplayChanged(int id) { }
    };

    // ---------- Helpers other classes call ----------

    static void start(Context c, int minutes) {
        Intent i = new Intent(c, AwakeService.class).setAction(ACTION_START).putExtra(EXTRA_MINUTES, minutes);
        c.startForegroundService(i);
    }

    static void stop(Context c) {
        AwakeService s = instance;
        if (s != null) {
            s.stopAwake();
        } else {
            // Service isn't running (e.g. the process was killed): just clean up.
            TimeoutOverride.restore(c);
            State.setOn(c, false, 0);
            State.refreshTile(c);
        }
    }

    // ---------- Service lifecycle ----------

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        displayManager = getSystemService(DisplayManager.class);
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();

        if (ACTION_STOP.equals(action)) {
            // Must still call startForeground if we were started with startForegroundService.
            tryStartInForeground(0);
            stopAwake();
            return START_NOT_STICKY;
        }

        long endAt;
        if (intent == null) {
            // Restarted by Android after being killed: resume where we were, if still wanted.
            if (!State.isOn(this)) {
                tryStartInForeground(0);
                stopAwake();
                return START_NOT_STICKY;
            }
            endAt = State.endAt(this);
        } else {
            int minutes = intent.getIntExtra(EXTRA_MINUTES, State.defaultMinutes(this));
            endAt = minutes > 0 ? System.currentTimeMillis() + minutes * 60_000L : 0;
        }

        if (!tryStartInForeground(endAt)) {
            // Android refused the foreground service: never pretend we are on.
            if (!active) {
                State.setOn(this, false, 0);
                State.refreshTile(this);
                stopSelf();
                return START_NOT_STICKY;
            }
            return START_STICKY; // keep the session that was already running unchanged
        }
        State.setOn(this, true, endAt);
        keepAwake();
        active = true;

        handler.removeCallbacks(autoOff);
        if (endAt > 0) handler.postDelayed(autoOff, Math.max(0, endAt - System.currentTimeMillis()));

        State.refreshTile(this);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        active = false;
        handler.removeCallbacks(autoOff);
        releaseAll();
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    // ---------- Keeping the screen on ----------

    private void keepAwake() {
        // 1. Wake lock
        if (wakeLock == null) {
            PowerManager pm = getSystemService(PowerManager.class);
            //noinspection deprecation  (still honoured; it is exactly what we want)
            wakeLock = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ON_AFTER_RELEASE,
                    "StayAwake:screen");
            wakeLock.setReferenceCounted(false);
        }
        if (!wakeLock.isHeld()) wakeLock.acquire();

        // 2. Invisible keep-screen-on window on every display (works in DeX)
        addOverlays();
        try {
            displayManager.unregisterDisplayListener(displayListener);
            displayManager.registerDisplayListener(displayListener, handler);
        } catch (Exception ignored) {
        }

        // 3. System screen-timeout override
        if (State.useTimeoutOverride(this)) TimeoutOverride.apply(this);
    }

    private void addOverlays() {
        removeOverlays();
        if (!Settings.canDrawOverlays(this)) return;
        for (Display d : displayManager.getDisplays()) {
            try {
                Context dc = createDisplayContext(d);
                Context wc = Build.VERSION.SDK_INT >= 30
                        ? dc.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
                        : dc;
                WindowManager wm = wc.getSystemService(WindowManager.class);
                View v = new View(wc);
                v.setKeepScreenOn(true);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        1, 1,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.START;
                lp.setTitle("StayAwake");
                wm.addView(v, lp);
                overlayWms.add(wm);
                overlayViews.add(v);
            } catch (Exception e) {
                Log.w(TAG, "Could not add overlay on display " + d.getDisplayId(), e);
            }
        }
    }

    private void removeOverlays() {
        for (int i = 0; i < overlayViews.size(); i++) {
            try {
                overlayWms.get(i).removeView(overlayViews.get(i));
            } catch (Exception ignored) {
            }
        }
        overlayWms.clear();
        overlayViews.clear();
    }

    private void releaseAll() {
        try {
            displayManager.unregisterDisplayListener(displayListener);
        } catch (Exception ignored) {
        }
        removeOverlays();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        TimeoutOverride.restore(this);
    }

    void stopAwake() {
        active = false;
        handler.removeCallbacks(autoOff);
        releaseAll();
        State.setOn(this, false, 0);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        State.refreshTile(this);
    }

    // ---------- Notification ----------

    private void createChannel() {
        NotificationChannel ch = new NotificationChannel(CHANNEL, getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    private boolean tryStartInForeground(long endAt) {
        try {
            startInForeground(endAt);
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not start in the foreground", e);
            return false;
        }
    }

    private void startInForeground(long endAt) {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, AwakeService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_tile)
                .setContentTitle(getString(R.string.notif_title))
                .setContentIntent(open)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .addAction(new Notification.Action.Builder(null, getString(R.string.turn_off), stop).build());
        if (endAt > 0) {
            b.setWhen(endAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                    .setContentText(getString(R.string.notif_timed,
                            android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(endAt))));
        } else {
            b.setShowWhen(false).setContentText(getString(R.string.notif_forever));
        }
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }

        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }
}
