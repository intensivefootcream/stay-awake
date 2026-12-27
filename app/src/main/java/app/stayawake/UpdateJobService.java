package app.stayawake;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.util.Log;

/** Runs the once-a-day update check when the device is online. */
public class UpdateJobService extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        UpdateManager.EXECUTOR.execute(() -> {
            try {
                if (State.autoUpdate(this)) {
                    Updates.Release r = UpdateManager.check(this);
                    if (r != null) UpdateManager.notifyAvailable(this, r);
                }
            } catch (Exception e) {
                Log.i("StayAwake", "Update check failed; will try again tomorrow", e);
            }
            jobFinished(params, false);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true; // try again later
    }
}
