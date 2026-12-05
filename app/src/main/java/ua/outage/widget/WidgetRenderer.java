package ua.outage.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

/** Builds the widget's RemoteViews from the cached schedule. */
final class WidgetRenderer {
    private WidgetRenderer() {}

    private static final int LABEL_COLOR = 0xB3FFFFFF;
    private static final int DEFAULT_WIDTH_DP = 250;
    private static final int PADDING_DP = 12; // Matches the root padding in widget.xml.

    static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScheduleWidget.class));
        if (ids.length == 0) return;

        long now = System.currentTimeMillis();
        Schedule schedule = Updater.current(context, now);
        for (int id : ids) {
            manager.updateAppWidget(id, build(context, schedule, now, barWidth(context, manager, id)));
        }
    }

    private static RemoteViews build(Context context, Schedule schedule, long now, int barWidth) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);

        if (schedule == null) {
            views.setViewVisibility(R.id.days, View.GONE);
            views.setViewVisibility(R.id.empty, View.VISIBLE);
        } else {
            views.setViewVisibility(R.id.days, View.VISIBLE);
            views.setViewVisibility(R.id.empty, View.GONE);
            bindDay(context, views, schedule.today, true, now, barWidth,
                    R.id.today_title, R.id.today_text, R.id.today_bar);
            bindDay(context, views, schedule.tomorrow, false, now, barWidth,
                    R.id.tomorrow_title, R.id.tomorrow_text, R.id.tomorrow_bar);
        }
        views.setTextViewText(R.id.status, Format.status(context, schedule));

        // An activity, not a broadcast: HyperOS/MIUI drop broadcasts without "Autostart" (see RefreshActivity).
        views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(
                context, 0, new Intent(context, RefreshActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        AppUpdate.Release update = AppUpdate.available(context);
        views.setViewVisibility(R.id.update_hint, update == null ? View.GONE : View.VISIBLE);
        if (update != null) {
            views.setTextViewText(R.id.update_hint, context.getString(R.string.widget_update, update.version));
            views.setOnClickPendingIntent(R.id.update_hint, PendingIntent.getActivity(
                    context, 1, new Intent(context, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        return views;
    }

    private static void bindDay(Context context, RemoteViews views, Schedule.Day day, boolean isToday,
                                long now, int barWidth, int titleId, int textId, int barId) {
        views.setTextViewText(titleId, Format.dayTitle(context, day, isToday));
        views.setTextViewText(textId, Format.describe(context, day));
        views.setTextColor(textId, Format.widgetColor(day));
        views.setImageViewBitmap(barId, BarRenderer.draw(
                context, day.halves, barWidth, isToday ? Format.dayFraction(now) : -1, LABEL_COLOR));
    }

    /** Immediate feedback for a tap: "Оновлюю графік…" in the status line until the refresh redraws. */
    static void showRefreshing(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScheduleWidget.class));
        if (ids.length == 0) return;
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
        views.setTextViewText(R.id.status, context.getString(R.string.updating));
        manager.partiallyUpdateAppWidget(ids, views);
    }

    /** Bar width in px, so the bitmap is drawn at the widget's real size (crisp, undistorted labels). */
    private static int barWidth(Context context, AppWidgetManager manager, int id) {
        int widthDp = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        if (widthDp <= 0) widthDp = DEFAULT_WIDTH_DP;
        float density = context.getResources().getDisplayMetrics().density;
        return Math.max(Math.round((widthDp - 2 * PADDING_DP) * density), 100);
    }
}
