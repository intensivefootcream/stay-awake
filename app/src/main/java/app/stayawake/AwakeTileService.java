package app.stayawake;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

/** The Quick Settings panel tile: tap to switch on/off, long-press to open the app. */
public class AwakeTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        refresh();
    }

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        refresh();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (State.isOn(this)) {
            AwakeService.stop(this);
            refresh();
            return;
        }
        if (isLocked()) {
            unlockAndRun(this::turnOn);
        } else {
            turnOn();
        }
    }

    private void turnOn() {
        try {
            AwakeService.start(this, State.defaultMinutes(this));
            State.setOn(this, true, 0); // optimistic; the service sets the real end time
            refresh();
        } catch (Exception e) {
            // Some Android versions block starting the service from the tile.
            // Fall back to a tiny invisible activity that starts it instead.
            Log.i("StayAwake", "Direct start blocked, using helper activity", e);
            Intent i = new Intent(this, ToggleActivity.class)
                    .putExtra(ToggleActivity.EXTRA_TURN_ON, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } else {
                //noinspection deprecation
                startActivityAndCollapse(i);
            }
        }
    }

    private void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = State.isOn(this);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel(getString(R.string.tile_label));
        t.setIcon(Icon.createWithResource(this, R.drawable.ic_tile));
        t.setSubtitle(on ? State.remainingText(this) : getString(R.string.off));
        if (Build.VERSION.SDK_INT >= 30) {
            t.setStateDescription(on ? getString(R.string.on) : getString(R.string.off));
        }
        t.updateTile();
    }
}
