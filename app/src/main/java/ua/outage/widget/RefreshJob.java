package ua.outage.widget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Background refresh via JobScheduler (available on every supported Android version, no libraries). */
public class RefreshJob extends JobService {
    private static final int ID_PERIODIC = 1;
    private static final int ID_NOW = 2;

    static void schedulePeriodic(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        for (JobInfo job : scheduler.getAllPendingJobs()) {
            if (job.getId() == ID_PERIODIC) return;
        }
        scheduler.schedule(new JobInfo.Builder(ID_PERIODIC, new ComponentName(context, RefreshJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(Config.REFRESH_INTERVAL_MS)
                .setPersisted(true)
                .build());
    }

    /** One-off refresh as soon as there is network. */
    static void runNow(Context context) {
        context.getSystemService(JobScheduler.class).schedule(
                new JobInfo.Builder(ID_NOW, new ComponentName(context, RefreshJob.class))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .build());
    }

    static void cancelAll(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        scheduler.cancel(ID_PERIODIC);
        scheduler.cancel(ID_NOW);
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                Updater.refresh(getApplicationContext());
                // Failures are shown on the widget; the periodic job retries anyway.
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
