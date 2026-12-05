package ua.outage.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

public class ScheduleWidget extends AppWidgetProvider {
    static final String ACTION_REFRESH = "ua.outage.widget.REFRESH";

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            Toast.makeText(context, R.string.updating, Toast.LENGTH_SHORT).show();
            RefreshJob.runNow(context);
        }
    }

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
