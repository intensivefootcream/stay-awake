package app.stayawake;

import android.Manifest;
import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Main screen: big on/off button, duration choice and a one-time setup checklist. */
public class MainActivity extends Activity {
    private static final int ACCENT = 0xFFC8813A;   // warm coffee orange
    private static final int OK = 0xFF2E9E5B;
    private static final int WARN = 0xFFD9822B;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    private TextView status, sub;
    private Button toggle;
    private final List<Button> durationButtons = new ArrayList<>();
    private Row notifRow, overlayRow, writeRow, batteryRow, tileRow;
    private Switch timeoutSwitch;
    private Switch updateSwitch;
    private TextView updateStatus;
    private Button updateButton;
    private Updates.Release pendingRelease;
    private boolean updateBusy;
    private String updateMessage; // transient status, e.g. "Downloading 1.5…"

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
        UpdateManager.schedule(this);
        handleUpdateIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleUpdateIntent(intent);
    }

    private void handleUpdateIntent(Intent intent) {
        if (intent != null && UpdateManager.ACTION_UPDATE.equals(intent.getAction())) {
            intent.setAction(null); // don't repeat after rotation
            UpdateManager.clearNotification(this);
            startUpdate();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    // ---------------- UI ----------------

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        // Keep the content a comfortable width on the big tablet / DeX window.
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - 2 * pad),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(column, colLp);

        TextView title = text(getString(R.string.app_name), 28, true);
        column.addView(title);

        // Status card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20), dp(24), dp(20), dp(24));
        card.setBackground(rounded(0x22C8813A, dp(20)));
        status = text("", 24, true);
        status.setGravity(Gravity.CENTER);
        sub = text("", 15, false);
        sub.setGravity(Gravity.CENTER);
        sub.setAlpha(0.75f);
        toggle = new Button(this);
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        toggle.setAllCaps(false);
        toggle.setTextColor(Color.WHITE);
        toggle.setPadding(dp(32), dp(14), dp(32), dp(14));
        toggle.setOnClickListener(v -> onToggle());
        card.addView(status);
        card.addView(sub, lp(0, dp(4)));
        card.addView(toggle, lp(0, dp(20)));
        column.addView(card, lp(0, dp(16)));

        // Duration
        column.addView(section(getString(R.string.duration_header)));
        LinearLayout durations = new LinearLayout(this);
        durations.setOrientation(LinearLayout.HORIZONTAL);
        for (int m : State.DURATIONS) {
            Button b = new Button(this);
            b.setAllCaps(false);
            b.setText(State.durationLabel(m));
            b.setOnClickListener(v -> {
                State.setDefaultMinutes(this, m);
                if (State.isOn(this)) AwakeService.start(this, m); // apply right away
                refresh();
            });
            b.setTag(m);
            durationButtons.add(b);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            p.setMargins(dp(3), 0, dp(3), 0);
            durations.addView(b, p);
        }
        column.addView(durations);
        TextView durHint = text(getString(R.string.duration_hint), 13, false);
        durHint.setAlpha(0.65f);
        column.addView(durHint, lp(0, dp(4)));

        // Setup checklist
        column.addView(section(getString(R.string.setup_header)));
        if (Build.VERSION.SDK_INT >= 33) {
            notifRow = new Row(column, getString(R.string.perm_notif), getString(R.string.perm_notif_why),
                    () -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1));
        }
        overlayRow = new Row(column, getString(R.string.perm_overlay), getString(R.string.perm_overlay_why),
                () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));
        writeRow = new Row(column, getString(R.string.perm_write), getString(R.string.perm_write_why),
                () -> startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));
        timeoutSwitch = new Switch(this);
        timeoutSwitch.setText(R.string.use_timeout);
        timeoutSwitch.setChecked(State.useTimeoutOverride(this));
        timeoutSwitch.setOnCheckedChangeListener((b, checked) -> {
            State.setUseTimeoutOverride(this, checked);
            if (checked && State.isOn(this)) TimeoutOverride.apply(this);
            if (!checked) TimeoutOverride.restore(this);
        });
        column.addView(timeoutSwitch, lp(dp(4), dp(4)));
        batteryRow = new Row(column, getString(R.string.perm_battery), getString(R.string.perm_battery_why),
                this::askBattery);
        tileRow = new Row(column, getString(R.string.add_tile), getString(R.string.add_tile_why),
                this::addTile);

        // Updates
        column.addView(section(getString(R.string.updates_header)));
        LinearLayout upd = new LinearLayout(this);
        upd.setOrientation(LinearLayout.HORIZONTAL);
        upd.setGravity(Gravity.CENTER_VERTICAL);
        upd.setPadding(dp(14), dp(12), dp(10), dp(12));
        upd.setBackground(rounded(0x14888888, dp(14)));
        updateStatus = text("", 15, true);
        upd.addView(updateStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        updateButton = new Button(this);
        updateButton.setAllCaps(false);
        updateButton.setMinWidth(dp(96));
        updateButton.setTextColor(Color.WHITE);
        updateButton.setOnClickListener(v -> {
            if (isNewerAvailable()) startUpdate(); else checkNow();
        });
        upd.addView(updateButton);
        column.addView(upd, lp(0, dp(8)));
        updateSwitch = new Switch(this);
        updateSwitch.setText(R.string.auto_update);
        updateSwitch.setChecked(State.autoUpdate(this));
        updateSwitch.setOnCheckedChangeListener((b, checked) -> {
            State.setAutoUpdate(this, checked);
            UpdateManager.schedule(this);
        });
        column.addView(updateSwitch, lp(dp(4), dp(8)));
        TextView updWhy = text(getString(R.string.auto_update_why), 13, false);
        updWhy.setAlpha(0.65f);
        column.addView(updWhy, lp(dp(4), dp(2)));

        TextView foot = text(getString(R.string.footer), 13, false);
        foot.setAlpha(0.6f);
        column.addView(foot, lp(0, dp(24)));
        return scroll;
    }

    private void refresh() {
        boolean on = State.isOn(this);
        status.setText(on ? R.string.status_on : R.string.status_off);
        sub.setText(on ? State.remainingText(this) : getString(R.string.status_off_sub));
        toggle.setText(on ? R.string.turn_off : R.string.turn_on);
        toggle.setBackground(rounded(on ? 0xFF6B6B6B : ACCENT, dp(28)));

        int sel = State.defaultMinutes(this);
        for (Button b : durationButtons) {
            boolean s = ((int) b.getTag()) == sel;
            b.setBackgroundTintList(ColorStateList.valueOf(s ? ACCENT : 0x33888888));
            b.setTextColor(s ? Color.WHITE : sub.getCurrentTextColor());
            b.setTypeface(null, s ? Typeface.BOLD : Typeface.NORMAL);
        }

        if (notifRow != null) {
            notifRow.set(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED);
        }
        overlayRow.set(Settings.canDrawOverlays(this));
        writeRow.set(Settings.System.canWrite(this));
        timeoutSwitch.setEnabled(Settings.System.canWrite(this));
        batteryRow.set(getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()));
        tileRow.setNeutral(getString(R.string.add));
        refreshUpdates();
    }

    // ---------------- Updates ----------------

    private boolean isNewerAvailable() {
        String avail = State.availableVersion(this);
        return avail != null && Updates.isNewer(avail, UpdateManager.currentVersion(this));
    }

    private void refreshUpdates() {
        String current = UpdateManager.currentVersion(this);
        boolean newer = isNewerAvailable();
        String status;
        if (updateMessage != null) {
            status = updateMessage;
        } else if (newer) {
            status = getString(R.string.update_available, current, State.availableVersion(this));
        } else if (State.lastUpdateCheck(this) > 0) {
            status = getString(R.string.update_current_checked, current, android.text.format.DateUtils
                    .getRelativeTimeSpanString(State.lastUpdateCheck(this), System.currentTimeMillis(),
                            android.text.format.DateUtils.MINUTE_IN_MILLIS));
        } else {
            status = getString(R.string.update_current, current);
        }
        updateStatus.setText(status);
        updateButton.setEnabled(!updateBusy);
        updateButton.setAlpha(updateBusy ? 0.5f : 1f);
        updateButton.setText(newer ? getString(R.string.update_to, State.availableVersion(this))
                : getString(R.string.check_now));
        updateButton.setBackgroundTintList(ColorStateList.valueOf(newer ? OK : ACCENT));
    }

    private void checkNow() {
        if (updateBusy) return;
        updateBusy = true;
        updateMessage = getString(R.string.update_checking);
        refresh();
        android.content.Context app = getApplicationContext();
        UpdateManager.EXECUTOR.execute(() -> {
            Updates.Release r = null;
            boolean failed = false;
            try {
                r = UpdateManager.check(app);
            } catch (Exception e) {
                failed = true;
            }
            Updates.Release found = r;
            boolean err = failed;
            runOnUiThread(() -> {
                pendingRelease = found;
                updateBusy = false;
                updateMessage = err ? getString(R.string.update_check_failed) : null;
                refresh();
            });
        });
    }

    /** Check (if needed), download, verify, then let Android ask the user to confirm. */
    private void startUpdate() {
        if (updateBusy) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, R.string.update_allow_install, Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        updateBusy = true;
        updateMessage = getString(R.string.update_checking);
        refresh();
        android.content.Context app = getApplicationContext();
        Updates.Release known = pendingRelease;
        UpdateManager.EXECUTOR.execute(() -> {
            Updates.Release r = known;
            boolean failed = false;
            if (r == null) {
                try {
                    r = UpdateManager.check(app);
                } catch (Exception e) {
                    failed = true;
                }
            }
            Updates.Release found = r;
            boolean err = failed;
            runOnUiThread(() -> {
                if (found == null) {
                    updateBusy = false;
                    updateMessage = err ? getString(R.string.update_check_failed) : null;
                    refresh();
                    return;
                }
                pendingRelease = found;
                UpdateInstaller.downloadAndInstall(this, found, (text, finished) -> {
                    updateMessage = text;
                    if (finished) {
                        updateBusy = false;
                        pendingRelease = null;
                    }
                    refresh();
                });
            });
        });
    }

    private void onToggle() {
        if (State.isOn(this)) {
            AwakeService.stop(this);
        } else {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, R.string.toast_overlay_tip, Toast.LENGTH_LONG).show();
            }
            AwakeService.start(this, State.defaultMinutes(this));
            State.setOn(this, true, 0);
        }
        handler.postDelayed(this::refresh, 150);
        refresh();
    }

    private void askBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void addTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            StatusBarManager sbm = getSystemService(StatusBarManager.class);
            sbm.requestAddTileService(new ComponentName(this, AwakeTileService.class),
                    getString(R.string.tile_label), Icon.createWithResource(this, R.drawable.ic_tile),
                    getMainExecutor(), result -> runOnUiThread(() -> {
                        int msg = (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                                ? R.string.tile_already : (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED)
                                ? R.string.tile_added : R.string.tile_manual;
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    }));
        } else {
            Toast.makeText(this, R.string.tile_manual, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------- Little view helpers ----------------

    /** One line of the setup checklist: label + why + status button. */
    private final class Row {
        final Button button;

        Row(LinearLayout parent, String label, String why, Runnable action) {
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(10), dp(12));
            row.setBackground(rounded(0x14888888, dp(14)));
            LinearLayout texts = new LinearLayout(MainActivity.this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(label, 16, true));
            TextView w = text(why, 13, false);
            w.setAlpha(0.7f);
            texts.addView(w);
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            button = new Button(MainActivity.this);
            button.setAllCaps(false);
            button.setMinWidth(dp(96));
            button.setOnClickListener(v -> action.run());
            row.addView(button);
            parent.addView(row, lp(0, dp(8)));
        }

        void set(boolean granted) {
            button.setText(granted ? "✓ Done" : "Allow");
            button.setTextColor(Color.WHITE);
            button.setBackgroundTintList(ColorStateList.valueOf(granted ? OK : WARN));
        }

        void setNeutral(String label) {
            button.setText(label);
            button.setTextColor(Color.WHITE);
            button.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        }
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView section(String s) {
        TextView t = text(s, 14, true);
        t.setTextColor(ACCENT);
        t.setPadding(0, dp(28), 0, dp(6));
        return t;
    }

    private LinearLayout.LayoutParams lp(int left, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(left, top, 0, 0);
        return p;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
