package app.stayawake;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Invisible control point for the Aster command palette.
 *
 * Only the signed Aster release may use it: the caller must arrive through
 * startActivityForResult (so Android reports its package), be
 * io.github.intensivefootcream.aster, and be signed with Aster's public release
 * certificate. Any identity in the extras is ignored. Rejected, unsupported or
 * invalid requests return RESULT_CANCELED without changing anything.
 *
 * Successful starts are only reported after the service confirms it is really
 * keeping the screen on with the requested end time.
 */
public final class AsterControl extends Activity {
    private static final String ASTER = "io.github.intensivefootcream.aster";
    /** SHA-256 of Aster's public release signing certificate. */
    private static final String ASTER_CERT_SHA256 =
            "bd109951a69bafdbd0519cc65bd67c799b021e79f4a006190193fabab8a1daf3";

    private static final long CONFIRM_TIMEOUT_MS = 4000;
    private static final long POLL_MS = 50;
    private static final long END_TOLERANCE_MS = 10_000;

    // Saved across an unexpected recreation so a request is never run twice.
    private static final String S_DONE = "done", S_CODE = "code", S_MSG = "msg", S_WAITING = "waiting",
            S_END = "expect_end", S_DEADLINE = "deadline", S_SUCCESS = "success";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean done, waiting;
    private int resultCode = RESULT_CANCELED;
    private String resultMessage;
    private long expectEnd, deadline;
    private String successMessage;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null) {
            resume(saved);
            return;
        }
        try {
            if (!trustedCaller()) {
                deliver(RESULT_CANCELED, null);
                return;
            }
            Intent in = getIntent();
            AsterRequest r = AsterRequest.parse(in.getStringExtra("command"),
                    in.hasExtra("minutes"), in.getExtras() == null ? null : in.getExtras().get("minutes"));
            if (r == null) {
                deliver(RESULT_CANCELED, "Use on, off, toggle, status or 1–1440 minutes");
                return;
            }
            handle(r);
        } catch (RuntimeException e) {
            deliver(RESULT_CANCELED, null);
        }
    }

    private boolean trustedCaller() {
        if (!ASTER.equals(getCallingPackage())) return false; // null unless started for a result
        byte[] cert = new byte[32];
        for (int i = 0; i < 32; i++) {
            cert[i] = (byte) Integer.parseInt(ASTER_CERT_SHA256.substring(i * 2, i * 2 + 2), 16);
        }
        return getPackageManager().hasSigningCertificate(ASTER, cert, PackageManager.CERT_INPUT_SHA256);
    }

    private void handle(AsterRequest r) {
        boolean on = AwakeService.isActive() && State.isOn(this);
        switch (r.resolve(on)) {
            case STATUS:
                deliver(RESULT_OK, AsterRequest.statusMessage(on, State.endAt(this), System.currentTimeMillis()));
                return;
            case OFF:
                AwakeService.stop(this);
                if (State.isOn(this)) deliver(RESULT_CANCELED, "Could not turn off");
                else deliver(RESULT_OK, "Off");
                return;
            case ON:
            default:
                int minutes = r.minutes != null ? r.minutes : State.defaultMinutes(this);
                expectEnd = minutes > 0 ? System.currentTimeMillis() + minutes * 60_000L : 0;
                successMessage = AsterRequest.onMessage(minutes);
                try {
                    AwakeService.start(this, minutes);
                } catch (RuntimeException e) {
                    deliver(RESULT_CANCELED, "Could not start. Open Stay Awake to check setup");
                    return;
                }
                waiting = true;
                deadline = SystemClock.elapsedRealtime() + CONFIRM_TIMEOUT_MS;
                poll();
        }
    }

    /** Wait (without blocking) until the service confirms the new session. */
    private void poll() {
        if (done) return;
        if (confirmed()) {
            deliver(RESULT_OK, successMessage);
        } else if (SystemClock.elapsedRealtime() > deadline) {
            deliver(RESULT_CANCELED, "Could not confirm. Open Stay Awake to check setup");
        } else {
            handler.postDelayed(this::poll, POLL_MS);
        }
    }

    private boolean confirmed() {
        if (!AwakeService.isActive() || !State.isOn(this)) return false;
        long end = State.endAt(this);
        if (expectEnd == 0) return end == 0;
        return Math.abs(end - expectEnd) <= END_TOLERANCE_MS;
    }

    private void deliver(int code, String message) {
        if (done) return;
        done = true;
        waiting = false;
        resultCode = code;
        resultMessage = message;
        handler.removeCallbacksAndMessages(null);
        setResult(code, message == null ? null : new Intent().putExtra("message", message));
        finish();
        overridePendingTransition(0, 0);
    }

    /** Recreated (e.g. process restored): re-deliver or keep confirming, never re-run. */
    private void resume(Bundle s) {
        if (s.getBoolean(S_DONE)) {
            done = false;
            deliver(s.getInt(S_CODE, RESULT_CANCELED), s.getString(S_MSG));
        } else if (s.getBoolean(S_WAITING)) {
            waiting = true;
            expectEnd = s.getLong(S_END);
            deadline = s.getLong(S_DEADLINE);
            successMessage = s.getString(S_SUCCESS);
            poll();
        } else {
            deliver(RESULT_CANCELED, null);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(S_DONE, done);
        out.putInt(S_CODE, resultCode);
        out.putString(S_MSG, resultMessage);
        out.putBoolean(S_WAITING, waiting);
        out.putLong(S_END, expectEnd);
        out.putLong(S_DEADLINE, deadline);
        out.putString(S_SUCCESS, successMessage);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
