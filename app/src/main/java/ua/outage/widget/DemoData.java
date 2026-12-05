package ua.outage.widget;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Fake schedule for the "demo" build: the same outages today and tomorrow,
 * 07:30–10:30, 12:00–15:30, 17:00–18:00 and 21:00–23:00. Same JSON shape as the real data.
 */
final class DemoData {
    private DemoData() {}

    /** Hour key ("1" = 00:00–01:00) → status; every other hour has power. */
    private static final String[][] OUTAGES = {
        {"8", "second"},                                  // 07:30–08:00
        {"9", "no"}, {"10", "no"},                        // 08:00–10:00
        {"11", "first"},                                  // 10:00–10:30
        {"13", "no"}, {"14", "no"}, {"15", "no"},         // 12:00–15:00
        {"16", "first"},                                  // 15:00–15:30
        {"18", "no"},                                     // 17:00–18:00
        {"22", "no"}, {"23", "no"},                       // 21:00–23:00
    };

    static String json(long now) throws JSONException {
        Calendar midnight = Calendar.getInstance(Config.KYIV, Locale.US);
        midnight.setTimeInMillis(now);
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        midnight.set(Calendar.MILLISECOND, 0);
        long today = midnight.getTimeInMillis() / 1000;
        midnight.add(Calendar.DAY_OF_MONTH, 1);
        long tomorrow = midnight.getTimeInMillis() / 1000;

        JSONObject data = new JSONObject()
                .put(String.valueOf(today), new JSONObject().put(Config.GROUP, hours()))
                .put(String.valueOf(tomorrow), new JSONObject().put(Config.GROUP, hours()));

        SimpleDateFormat update = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US);
        update.setTimeZone(Config.KYIV);
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));

        JSONObject fact = new JSONObject()
                .put("data", data)
                .put("update", update.format(new Date(now)))
                .put("today", today);
        return new JSONObject()
                .put("fact", fact)
                .put("lastUpdated", iso.format(new Date(now)))
                .toString();
    }

    private static JSONObject hours() throws JSONException {
        JSONObject hours = new JSONObject();
        for (int h = 1; h <= 24; h++) hours.put(String.valueOf(h), "yes");
        for (String[] outage : OUTAGES) hours.put(outage[0], outage[1]);
        return hours;
    }
}
