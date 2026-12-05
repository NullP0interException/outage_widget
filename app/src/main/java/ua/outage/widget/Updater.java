package ua.outage.widget;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

/** Downloads, validates and caches the schedule, then redraws the widgets. Call off the main thread. */
final class Updater {
    private Updater() {}

    static synchronized boolean refresh(Context context) {
        boolean ok;
        try {
            String json = Net.download(context);
            // Validate before replacing the cache, so a broken response never wipes good data.
            Schedule.parse(json, Config.GROUP, System.currentTimeMillis(), Config.KYIV);
            if (!isOlderThanCache(context, json)) Store.saveJson(context, json);
            Store.setResult(context, null);
            ok = true;
        } catch (Exception e) {
            Store.setResult(context, Format.error(context, e));
            ok = false;
        }
        AppUpdate.checkIfDue(context);
        WidgetRenderer.updateAll(context);
        return ok;
    }

    /** The cached schedule, or null if there is none yet. */
    static Schedule current(Context context, long now) {
        String json = Store.loadJson(context);
        if (json == null) return null;
        try {
            return Schedule.parse(json, Config.GROUP, now, Config.KYIV);
        } catch (JSONException e) {
            return null;
        }
    }

    /** The jsDelivr fallback can lag behind; never replace newer data with it. */
    private static boolean isOlderThanCache(Context context, String json) {
        String cached = Store.loadJson(context);
        if (cached == null) return false;
        try {
            String fresh = new JSONObject(json).optString("lastUpdated", "");
            String old = new JSONObject(cached).optString("lastUpdated", "");
            // ISO-8601 UTC timestamps compare correctly as strings.
            return !fresh.isEmpty() && !old.isEmpty() && fresh.compareTo(old) < 0;
        } catch (JSONException e) {
            return false;
        }
    }
}
