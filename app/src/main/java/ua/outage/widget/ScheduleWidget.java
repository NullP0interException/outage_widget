package ua.outage.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** Taps on the widget go to {@link RefreshActivity}. */
public class ScheduleWidget extends AppWidgetProvider {

    /**
     * Called on add, after reboot and every 30 min (updatePeriodMillis). Redrawing from the cache
     * here moves "today" forward at midnight and the "now" marker even when offline.
     */
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        WidgetRenderer.updateAll(context);
        RefreshJob.schedulePeriodic(context);
        if (System.currentTimeMillis() - Store.fetchedAt(context) > Config.REFRESH_INTERVAL_MS) {
            RefreshJob.runNow(context);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        WidgetRenderer.updateAll(context); // Size changed: redraw the bars at the new width.
    }

    @Override
    public void onDisabled(Context context) {
        RefreshJob.cancelAll(context);
    }
}
