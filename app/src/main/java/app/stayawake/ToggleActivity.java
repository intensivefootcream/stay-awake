package app.stayawake;

import android.app.Activity;
import android.os.Bundle;

/** Invisible, instantly-closing activity used as a fallback by the tile. */
public class ToggleActivity extends Activity {
    static final String EXTRA_TURN_ON = "turn_on";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean turnOn = getIntent().getBooleanExtra(EXTRA_TURN_ON, !State.isOn(this));
        if (turnOn) {
            AwakeService.start(this, State.defaultMinutes(this));
        } else {
            AwakeService.stop(this);
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
